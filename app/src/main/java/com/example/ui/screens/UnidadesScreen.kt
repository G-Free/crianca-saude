package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.*
import com.example.ui.theme.*

@SuppressLint("MissingPermission")
private fun readLastKnownCoarseLocation(context: Context): Pair<Double, Double>? {
  val granted = ContextCompat.checkSelfPermission(
    context,
    Manifest.permission.ACCESS_COARSE_LOCATION
  ) == PackageManager.PERMISSION_GRANTED
  if (!granted) return null
  return try {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val loc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
      ?: lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
    loc?.let { it.latitude to it.longitude }
  } catch (_: Exception) {
    null
  }
}

@Composable
fun UnidadesScreen(
  child: Child,
  vaccines: List<VaccineRecord>,
  facilities: List<HealthDirectoryFacility>,
  favoriteIds: Set<String>,
  userReferencePoint: Pair<Double, Double>?,
  userReferenceLabel: String,
  activeRole: UserRole,
  isReadingMode: Boolean,
  initialVaccineFilter: String? = null,
  onClearInitialVaccineFilter: () -> Unit = {},
  onToggleFavorite: (String) -> Unit,
  onSetGeoReference: (label: String, lat: Double, lng: Double) -> Unit,
  onAddFacility: (HealthDirectoryFacility) -> Unit,
  onReportIncorrectInfo: (facilityId: String, facilityName: String, fieldReported: String, details: String) -> Unit,
  onUpdateVerificationStatus: (facilityId: String, status: FacilityVerificationStatus, note: String) -> Unit
) {
  val context = LocalContext.current

  var viewMode by remember { mutableStateOf("LIST") } // LIST, MAP, FAVORITES
  var searchQuery by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf("ALL") }
  var selectedService by remember { mutableStateOf("ALL") }
  var selectedProvince by remember { mutableStateOf("ALL") }
  var selectedMunicipality by remember { mutableStateOf("ALL") }
  var selectedNeighborhood by remember { mutableStateOf("ALL") }
  var selectedSector by remember { mutableStateOf("ALL") }
  var sortByProximity by remember { mutableStateOf(true) }
  var showAdvancedFilters by remember { mutableStateOf(false) }

  var selectedFacilityForDetail by remember { mutableStateOf<HealthDirectoryFacility?>(null) }
  var showAddFacilityDialog by remember { mutableStateOf(false) }
  var showZonePickerDialog by remember { mutableStateOf(false) }

  // Pending / overdue vaccines for vaccination session discovery
  val pendingVaccines = remember(vaccines) {
    vaccines.filter { it.status == "OVERDUE" || it.status == "UPCOMING" }
      .sortedWith(compareBy<VaccineRecord> { if (it.status == "OVERDUE") 0 else 1 }.thenBy { it.targetAgeMonths })
  }

  var activePendingVaccineId by remember(initialVaccineFilter, pendingVaccines) {
    val matchedByFilter = initialVaccineFilter?.let { filter ->
      pendingVaccines.firstOrNull {
        it.vaccineCode.contains(filter, ignoreCase = true) ||
          it.vaccineName.contains(filter, ignoreCase = true) ||
          it.id == filter
      }?.id
    }
    mutableStateOf(matchedByFilter ?: pendingVaccines.firstOrNull()?.id)
  }

  LaunchedEffect(initialVaccineFilter) {
    if (!initialVaccineFilter.isNullOrBlank()) {
      selectedCategory = "VACCINATION"
      selectedService = "Vacinação"
      viewMode = "LIST"
    }
  }

  val activePendingVaccine = pendingVaccines.firstOrNull { it.id == activePendingVaccineId }
  val vaccineSessionMatches = remember(activePendingVaccine, facilities, userReferencePoint) {
    activePendingVaccine?.let { vac ->
      findVaccinationUnitsForVaccine(
        vaccineCodeOrName = "${vac.vaccineCode} ${vac.vaccineName}",
        facilities = facilities,
        userLat = userReferencePoint?.first,
        userLng = userReferencePoint?.second
      )
    } ?: emptyList()
  }

  val locationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      val coords = readLastKnownCoarseLocation(context)
      if (coords != null) {
        onSetGeoReference("Localização GPS Actual", coords.first, coords.second)
        sortByProximity = true
        Toast.makeText(context, "Proximidade actualizada via GPS.", Toast.LENGTH_SHORT).show()
      } else {
        Toast.makeText(context, "GPS indisponível no dispositivo; mantenha a zona seleccionada.", Toast.LENGTH_SHORT).show()
      }
    } else {
      Toast.makeText(context, "Pode escolher o seu município/bairro manualmente.", Toast.LENGTH_SHORT).show()
    }
  }

  val availableProvinces = remember(facilities) {
    listOf("ALL") + facilities.map { it.province }.filter { it.isNotBlank() }.distinct().sorted()
  }
  val availableMunicipalities = remember(facilities, selectedProvince) {
    listOf("ALL") + facilities
      .filter { selectedProvince == "ALL" || it.province.equals(selectedProvince, ignoreCase = true) }
      .map { it.municipality }.filter { it.isNotBlank() }.distinct().sorted()
  }
  val availableNeighborhoods = remember(facilities, selectedProvince, selectedMunicipality) {
    listOf("ALL") + facilities
      .filter {
        (selectedProvince == "ALL" || it.province.equals(selectedProvince, ignoreCase = true)) &&
          (selectedMunicipality == "ALL" || it.municipality.equals(selectedMunicipality, ignoreCase = true))
      }
      .map { it.neighborhood }.filter { it.isNotBlank() }.distinct().sorted()
  }

  val filteredFacilities = remember(
    facilities,
    searchQuery,
    selectedCategory,
    selectedService,
    selectedProvince,
    selectedMunicipality,
    selectedNeighborhood,
    selectedSector,
    viewMode,
    favoriteIds,
    sortByProximity,
    userReferencePoint
  ) {
    filterHealthFacilities(
      facilities = facilities,
      query = searchQuery,
      categoryFilter = selectedCategory,
      serviceFilter = selectedService,
      provinceFilter = selectedProvince,
      municipalityFilter = selectedMunicipality,
      neighborhoodFilter = selectedNeighborhood,
      sectorFilter = selectedSector,
      favoritesOnly = viewMode == "FAVORITES",
      favoriteIds = favoriteIds,
      sortByProximity = sortByProximity,
      userLat = userReferencePoint?.first,
      userLng = userReferencePoint?.second
    )
  }

  // Modal Detail Sheet
  selectedFacilityForDetail?.let { detailFac ->
    val liveFacility = facilities.firstOrNull { it.id == detailFac.id } ?: detailFac
    val dist = userReferencePoint?.let {
      calculateDistanceKm(it.first, it.second, liveFacility.latitude, liveFacility.longitude)
    }
    FacilityDetailModal(
      facility = liveFacility,
      isFavorite = liveFacility.id in favoriteIds,
      distanceKm = dist,
      activeRole = activeRole,
      onDismiss = { selectedFacilityForDetail = null },
      onToggleFavorite = { onToggleFavorite(liveFacility.id) },
      onReportIncorrectInfo = { field, details ->
        onReportIncorrectInfo(liveFacility.id, liveFacility.name, field, details)
      },
      onUpdateVerificationStatus = { status, note ->
        onUpdateVerificationStatus(liveFacility.id, status, note)
      }
    )
    return
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    contentPadding = PaddingValues(top = 14.dp, bottom = 32.dp)
  ) {
    // 1. Header & Mode Switcher (Lista / Mapa / Favoritos)
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, Blue100),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Unidades de Saúde",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = Blue900
              )
              Text(
                text = "Postos de vacinação, clínicas e hospitais pediátricos",
                style = MaterialTheme.typography.bodySmall,
                color = Slate600
              )
            }
            if (!isReadingMode) {
              FilledTonalButton(
                onClick = { showAddFacilityDialog = true },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("unidades_add_button")
              ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Sugerir", fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }
            }
          }

          // Mode Switcher Pills
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            ModePillButton(
              selected = viewMode == "LIST",
              icon = Icons.Default.FormatListBulleted,
              label = "Lista (${filteredFacilities.size})",
              onClick = { viewMode = "LIST" },
              modifier = Modifier.weight(1f).testTag("unidades_mode_list")
            )
            ModePillButton(
              selected = viewMode == "MAP",
              icon = Icons.Default.Map,
              label = "Ver no mapa",
              onClick = { viewMode = "MAP" },
              modifier = Modifier.weight(1f).testTag("unidades_mode_map")
            )
            ModePillButton(
              selected = viewMode == "FAVORITES",
              icon = Icons.Default.Bookmark,
              label = "Favoritos (${favoriteIds.size})",
              onClick = { viewMode = "FAVORITES" },
              modifier = Modifier.weight(1f).testTag("unidades_mode_favorites")
            )
          }

          // Trust Disclaimer
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = Sky100.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(Icons.Default.Info, contentDescription = null, tint = Sky700, modifier = Modifier.size(14.dp))
              Text(
                text = "Contactos e disponibilidade de vacinas sujeitos a confirmação junto da unidade.",
                fontSize = 11.sp,
                color = Sky700,
                fontWeight = FontWeight.Medium
              )
            }
          }
        }
      }
    }

    // 2. Search Bar + Proximity & Location Reference
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Pesquisar clínica, hospital ou posto...", fontSize = 13.sp) },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Pesquisar", tint = Blue700) },
          trailingIcon = {
            if (searchQuery.isNotBlank()) {
              IconButton(onClick = { searchQuery = "" }) {
                Icon(Icons.Default.Close, contentDescription = "Limpar pesquisa")
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("unidades_search_input")
        )

        // Proximity & Location Controls Row
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          FilterChip(
            selected = sortByProximity,
            onClick = { sortByProximity = !sortByProximity },
            leadingIcon = { Icon(Icons.Default.NearMe, contentDescription = null, modifier = Modifier.size(15.dp)) },
            label = { Text("Perto de mim", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
            modifier = Modifier.testTag("unidades_proximity_chip")
          )

          AssistChip(
            onClick = { showZonePickerDialog = true },
            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = Blue700, modifier = Modifier.size(15.dp)) },
            label = { Text(userReferenceLabel, fontSize = 11.sp) }
          )

          AssistChip(
            onClick = {
              val existing = readLastKnownCoarseLocation(context)
              if (existing != null) {
                onSetGeoReference("Localização GPS Actual", existing.first, existing.second)
                sortByProximity = true
                Toast.makeText(context, "Localização GPS actualizada.", Toast.LENGTH_SHORT).show()
              } else {
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
              }
            },
            leadingIcon = { Icon(Icons.Default.MyLocation, contentDescription = null, tint = Emerald700, modifier = Modifier.size(15.dp)) },
            label = { Text("Usar GPS", fontSize = 11.sp) }
          )

          FilterChip(
            selected = showAdvancedFilters,
            onClick = { showAdvancedFilters = !showAdvancedFilters },
            leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp)) },
            label = { Text("Filtros", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
            modifier = Modifier.testTag("unidades_toggle_filters")
          )
        }
      }
    }

    // 3. Primary Categories Row (Vacinação, Clínicas, Hospitais, etc.)
    item {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        val categories = listOf(
          "ALL" to "Todas",
          "VACCINATION" to "Vacinação",
          "HEALTH_CENTER" to "Centros de Saúde",
          "CLINIC" to "Clínicas",
          "HOSPITAL" to "Hospitais",
          "PEDIATRIC_EMERGENCY" to "Urgência Pediátrica",
          "LAB" to "Laboratórios",
          "PHARMACY" to "Farmácias"
        )
        categories.forEach { (key, label) ->
          FilterChip(
            selected = selectedCategory == key,
            onClick = { selectedCategory = key },
            label = { Text(label, fontSize = 12.sp, fontWeight = if (selectedCategory == key) FontWeight.Bold else FontWeight.Normal) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = Blue700,
              selectedLabelColor = Color.White
            ),
            modifier = Modifier.testTag("unidades_cat_$key")
          )
        }
      }
    }

    // 4. Expandable Filters Panel (Service, Province, Municipality, Bairro, Sector)
    item {
      AnimatedVisibility(visible = showAdvancedFilters) {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("Filtrar por Serviço & Localização", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
              TextButton(
                onClick = {
                  selectedCategory = "ALL"
                  selectedService = "ALL"
                  selectedProvince = "ALL"
                  selectedMunicipality = "ALL"
                  selectedNeighborhood = "ALL"
                  selectedSector = "ALL"
                  onClearInitialVaccineFilter()
                },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
              ) {
                Text("Limpar tudo", fontSize = 11.sp)
              }
            }

            // Service Filters
            Text("Serviço:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate600)
            Row(
              modifier = Modifier.horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              listOf(
                "ALL" to "Todos",
                "Vacinação" to "Vacinação",
                "Pediatria" to "Pediatria",
                "Urgência pediátrica" to "Urgência pediátrica",
                "Consulta externa" to "Consulta externa",
                "Saúde infantil" to "Saúde infantil"
              ).forEach { (key, label) ->
                FilterChip(
                  selected = selectedService == key,
                  onClick = { selectedService = key },
                  label = { Text(label, fontSize = 11.sp) }
                )
              }
            }

            // Province Filter
            Text("Província:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate600)
            Row(
              modifier = Modifier.horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              availableProvinces.forEach { prov ->
                FilterChip(
                  selected = selectedProvince == prov,
                  onClick = {
                    selectedProvince = prov
                    selectedMunicipality = "ALL"
                    selectedNeighborhood = "ALL"
                  },
                  label = { Text(if (prov == "ALL") "Todas" else prov, fontSize = 11.sp) }
                )
              }
            }

            // Municipality Filter
            Text("Município:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate600)
            Row(
              modifier = Modifier.horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              availableMunicipalities.forEach { mun ->
                FilterChip(
                  selected = selectedMunicipality == mun,
                  onClick = {
                    selectedMunicipality = mun
                    selectedNeighborhood = "ALL"
                  },
                  label = { Text(if (mun == "ALL") "Todos" else mun, fontSize = 11.sp) }
                )
              }
            }

            // Neighborhood Filter
            if (availableNeighborhoods.size > 1) {
              Text("Bairro:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate600)
              Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                availableNeighborhoods.forEach { bairro ->
                  FilterChip(
                    selected = selectedNeighborhood == bairro,
                    onClick = { selectedNeighborhood = bairro },
                    label = { Text(if (bairro == "ALL") "Todos" else bairro, fontSize = 11.sp) }
                  )
                }
              }
            }

            // Public / Private Sector Filter
            Text("Natureza do Atendimento:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate600)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf("ALL" to "Todos", "PUBLIC" to "Público", "PRIVATE" to "Privado / Seguro").forEach { (key, label) ->
                FilterChip(
                  selected = selectedSector == key,
                  onClick = { selectedSector = key },
                  label = { Text(label, fontSize = 11.sp) }
                )
              }
            }
          }
        }
      }
    }

    // 5. Vaccination Sessions Matcher for Child's Pending Vaccines
    if (pendingVaccines.isNotEmpty()) {
      item {
        Card(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("pending_vaccine_sessions_card"),
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = Emerald50),
          border = BorderStroke(1.dp, Emerald500.copy(alpha = 0.45f))
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(shape = CircleShape, color = Emerald600, modifier = Modifier.size(30.dp)) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Vaccines, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                  }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                  Text(
                    text = "Sessões para Vacinas Pendentes • ${child.fullName}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Emerald900
                  )
                  Text(
                    text = "Calendário PAV Angola ligado às unidades com vacinação",
                    fontSize = 11.sp,
                    color = Emerald700
                  )
                }
              }
              if (!initialVaccineFilter.isNullOrBlank()) {
                TextButton(
                  onClick = onClearInitialVaccineFilter,
                  contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                  Text("Limpar", fontSize = 11.sp, color = Emerald800)
                }
              }
            }

            // Selector chips for pending/overdue vaccines
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              pendingVaccines.take(5).forEach { vac ->
                val isOverdue = vac.status == "OVERDUE"
                FilterChip(
                  selected = vac.id == activePendingVaccine?.id,
                  onClick = { activePendingVaccineId = vac.id },
                  label = {
                    Text(
                      text = "${vac.vaccineCode} ${if (isOverdue) "(Atraso)" else ""}",
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold
                    )
                  },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = if (isOverdue) EmergencyRed else Emerald700,
                    selectedLabelColor = Color.White
                  )
                )
              }
            }

            activePendingVaccine?.let { vac ->
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text(
                      text = "${vac.vaccineName} (${vac.doseLabel})",
                      fontWeight = FontWeight.Bold,
                      fontSize = 13.sp,
                      color = Slate900,
                      modifier = Modifier.weight(1f)
                    )
                    Surface(
                      shape = RoundedCornerShape(6.dp),
                      color = if (vac.status == "OVERDUE") EmergencyRedContainer else Sky100
                    ) {
                      Text(
                        text = if (vac.status == "OVERDUE") "Em atraso" else "Recomendada",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (vac.status == "OVERDUE") EmergencyRedText else Sky700,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                      )
                    }
                  }
                  Text(
                    text = "Data recomendada (PAV): ${vac.scheduledDate.ifBlank { "${vac.targetAgeMonths} meses" }}",
                    fontSize = 11.sp,
                    color = Slate600
                  )

                  if (vaccineSessionMatches.isEmpty()) {
                    Text(
                      text = "Nenhuma unidade com sessão confirmada neste filtro. Contacte o centro de saúde habitual.",
                      fontSize = 11.sp,
                      color = Amber700
                    )
                  } else {
                    vaccineSessionMatches.take(3).forEach { match ->
                      Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Slate50,
                        border = BorderStroke(1.dp, Slate200),
                        modifier = Modifier
                          .fillMaxWidth()
                          .clickable { selectedFacilityForDetail = match.facility }
                      ) {
                        Row(
                          modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                          verticalAlignment = Alignment.CenterVertically
                        ) {
                          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                              text = match.facility.name,
                              fontSize = 12.sp,
                              fontWeight = FontWeight.Bold,
                              color = Slate900
                            )
                            Text(
                              text = "Sessões: ${match.matchingSessionText}",
                              fontSize = 11.sp,
                              color = Emerald800
                            )
                            Text(
                              text = buildString {
                                append(if (match.isVaccineConfirmedAtFacility) "Vacina referenciada • Confirmar stock ao ligar" else "Não confirmada / Desactualizada — ligue antes")
                                match.distanceKm?.let { append(" • ${formatDistanceKm(it)}") }
                              },
                              fontSize = 10.sp,
                              color = if (match.isVaccineConfirmedAtFacility) Slate600 else Amber700,
                              fontWeight = if (match.isVaccineConfirmedAtFacility) FontWeight.Normal else FontWeight.Bold
                            )
                          }
                          IconButton(
                            onClick = { dialPhoneNumber(context, match.facility.phone) },
                            modifier = Modifier.size(36.dp)
                          ) {
                            Icon(Icons.Default.Call, contentDescription = "Confirmar por telefone", tint = SuccessGreen, modifier = Modifier.size(18.dp))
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
      }
    }

    // 6. Map or List Content
    if (viewMode == "MAP") {
      item {
        UnidadesGeoMapView(
          facilities = filteredFacilities,
          userReferencePoint = userReferencePoint,
          userReferenceLabel = userReferenceLabel,
          favoriteIds = favoriteIds,
          onOpenDetails = { selectedFacilityForDetail = it },
          onToggleFavorite = onToggleFavorite
        )
      }
    } else {
      if (filteredFacilities.isEmpty()) {
        item {
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(
                imageVector = if (viewMode == "FAVORITES") Icons.Default.BookmarkBorder else Icons.Default.SearchOff,
                contentDescription = null,
                tint = Slate400,
                modifier = Modifier.size(38.dp)
              )
              Text(
                text = if (viewMode == "FAVORITES") "Nenhuma unidade nos favoritos" else "Nenhuma unidade encontrada",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = if (viewMode == "FAVORITES") {
                  "Toque no ícone de favorito numa unidade para a guardar aqui para acesso rápido."
                } else {
                  "Ajuste a pesquisa ou limpe os filtros de serviço e localização."
                },
                style = MaterialTheme.typography.bodySmall,
                color = Slate600
              )
            }
          }
        }
      } else {
        items(filteredFacilities, key = { it.id }) { fac ->
          val distKm = userReferencePoint?.let {
            calculateDistanceKm(it.first, it.second, fac.latitude, fac.longitude)
          }
          val isFav = fac.id in favoriteIds
          FacilitySummaryCard(
            facility = fac,
            distanceKm = distKm,
            isFavorite = isFav,
            onOpenDetail = { selectedFacilityForDetail = fac },
            onCall = { dialPhoneNumber(context, fac.phone) },
            onDirections = { openMapsDirections(context, fac.latitude, fac.longitude, fac.name) },
            onToggleFavorite = { onToggleFavorite(fac.id) }
          )
        }
      }
    }
  }

  // Zone / Reference Location Picker Dialog
  if (showZonePickerDialog) {
    AlertDialog(
      onDismissRequest = { showZonePickerDialog = false },
      title = { Text("Escolher Zona de Referência", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Usado para calcular a distância aproximada até às unidades de saúde.",
            fontSize = 12.sp,
            color = Slate600
          )
          SeedDataAngola.ANGOLA_PROVINCE_CENTROIDS.forEach { (label, coords) ->
            val selected = userReferenceLabel == label
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = if (selected) Blue50 else Slate100,
              border = if (selected) BorderStroke(1.dp, Blue600) else null,
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  onSetGeoReference(label, coords.first, coords.second)
                  sortByProximity = true
                  showZonePickerDialog = false
                }
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(label, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = Blue700, modifier = Modifier.size(16.dp))
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showZonePickerDialog = false }) { Text("Fechar") }
      }
    )
  }

  if (showAddFacilityDialog) {
    AddHealthFacilityDialog(
      onDismiss = { showAddFacilityDialog = false },
      onAdd = { newFac ->
        onAddFacility(newFac)
        Toast.makeText(context, "Unidade adicionada (Pendente de validação).", Toast.LENGTH_SHORT).show()
      }
    )
  }
}

@Composable
private fun ModePillButton(
  selected: Boolean,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = if (selected) Blue700 else Slate100,
    modifier = modifier
      .height(40.dp)
      .clickable { onClick() }
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 8.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Icon(icon, contentDescription = null, tint = if (selected) Color.White else Slate700, modifier = Modifier.size(15.dp))
      Spacer(modifier = Modifier.width(4.dp))
      Text(
        text = label,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = if (selected) Color.White else Slate800,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun FacilitySummaryCard(
  facility: HealthDirectoryFacility,
  distanceKm: Double?,
  isFavorite: Boolean,
  onOpenDetail: () -> Unit,
  onCall: () -> Unit,
  onDirections: () -> Unit,
  onToggleFavorite: () -> Unit
) {
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onOpenDetail() }
      .testTag("unidade_card_${facility.id}"),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(
      width = 1.dp,
      color = if (facility.hasPediatricEmergency) EmergencyRed.copy(alpha = 0.25f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
    ),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = facility.name,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Slate900
          )
          Text(
            text = "${facility.establishmentTypeLabel.ifBlank { categoryShortLabel(facility.category) }} • ${facility.provinceCity}",
            style = MaterialTheme.typography.labelSmall,
            color = Sky700,
            fontWeight = FontWeight.SemiBold
          )
        }
        if (distanceKm != null) {
          Surface(shape = RoundedCornerShape(8.dp), color = Blue50) {
            Text(
              text = formatDistanceKm(distanceKm),
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = Blue700,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
          }
        }
      }

      // Status & Badges Row
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        VerificationBadgeChip(facility.verificationStatus, facility.isIllustrative)
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = if (facility.sector == FacilitySector.PUBLIC) Blue50 else Teal100
        ) {
          Text(
            text = facility.sector.labelPt,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (facility.sector == FacilitySector.PUBLIC) Blue700 else Teal800,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
          )
        }
        if (facility.hasPediatricEmergency) {
          Surface(shape = RoundedCornerShape(8.dp), color = EmergencyRedContainer) {
            Text(
              text = "Urgência Pediátrica",
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = EmergencyRedText,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
            )
          }
        }
      }

      // Address & Hours
      if (facility.address.isNotBlank()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          Icon(Icons.Default.Place, contentDescription = null, tint = Slate500, modifier = Modifier.size(14.dp))
          Text(facility.address, fontSize = 12.sp, color = Slate700, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(Icons.Default.Schedule, contentDescription = null, tint = Slate500, modifier = Modifier.size(14.dp))
        Text(facility.hours, fontSize = 12.sp, color = Slate700)
      }
      if (facility.vaccinationDaysHours.isNotBlank()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          Icon(Icons.Default.Vaccines, contentDescription = null, tint = Emerald700, modifier = Modifier.size(14.dp))
          Text("Vacinação: ${facility.vaccinationDaysHours}", fontSize = 11.sp, color = Emerald800, fontWeight = FontWeight.Medium)
        }
      }

      Text(
        text = "Última confirmação: ${facility.lastConfirmedDate} • Contactos sujeitos a confirmação",
        fontSize = 10.sp,
        color = Slate500
      )

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

      // 3 Quick Actions + Ver Ficha
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Button(
          onClick = onCall,
          colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("unidade_call_${facility.id}")
        ) {
          Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(14.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Ligar", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
          onClick = onDirections,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("unidade_directions_${facility.id}")
        ) {
          Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(14.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Como chegar", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }

        IconButton(
          onClick = onToggleFavorite,
          modifier = Modifier
            .size(38.dp)
            .background(if (isFavorite) Amber100 else Slate100, RoundedCornerShape(10.dp))
            .testTag("unidade_fav_${facility.id}")
        ) {
          Icon(
            imageVector = if (isFavorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
            contentDescription = "Guardar favorito",
            tint = if (isFavorite) Amber700 else Slate600,
            modifier = Modifier.size(18.dp)
          )
        }
      }
    }
  }
}
