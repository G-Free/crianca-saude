package ao.gfree.criancasaude.domain

import ao.gfree.criancasaude.core.formatDecimal
import ao.gfree.criancasaude.core.newId
import ao.gfree.criancasaude.core.nowMillis
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.serialization.Serializable

private fun toRadians(deg: Double): Double = deg * PI / 180.0

@Serializable
data class Child(
  val id: String = newId(),
  val userId: String = "",
  val fullName: String = "",
  val birthDate: String = "", // AAAA-MM-DD
  val gender: String = "M", // "M" or "F"
  val bloodType: String = "", // vazio = desconhecido
  val allergies: String = "",
  val chronicConditions: String = "",
  val emergencyContactName: String = "",
  val emergencyContactPhone: String = "",
  val secondaryContactName: String = "",
  val secondaryContactPhone: String = "",
  val healthCenter: String = "",
  val photoUri: String = "",
  val updatedAt: Long = 0L
)

@Serializable
data class VaccineRecord(
  val id: String = newId(),
  val userId: String = "",
  val childId: String = "",
  val vaccineCode: String = "",
  val vaccineName: String = "",
  val doseLabel: String = "",
  val targetAgeMonths: Int = 0,
  val status: String = "UPCOMING", // COMPLETED, UPCOMING, OVERDUE
  val scheduledDate: String = "",
  val administeredDate: String = "",
  val batchNumber: String = "",
  val manufacturer: String = "",
  val healthPost: String = "",
  val vaccinatorName: String = "",
  val notes: String = "",
  val updatedAt: Long = 0L
)

@Serializable
data class GrowthRecord(
  val id: String = newId(),
  val userId: String = "",
  val childId: String = "",
  val date: String = "",
  val ageMonths: Int = 0,
  val weightKg: Double = 0.0,
  val heightCm: Double = 0.0,
  val headCircumferenceCm: Double = 0.0,
  val nutritionalStatus: String = "EUTROPHIC", // EUTROPHIC, UNDERWEIGHT, OVERWEIGHT, RISK
  val notes: String = "",
  val updatedAt: Long = 0L
)

@Serializable
data class Medication(
  val id: String = newId(),
  val userId: String = "",
  val childId: String = "",
  val name: String = "",
  val dosage: String = "",
  val frequencyHours: Int = 8,
  val startDate: String = "",
  val durationDays: Int = 7,
  val instructions: String = "",
  val active: Boolean = true,
  val nextDoseTime: String = "",
  val dosesTakenToday: Int = 0,
  val totalDosesToday: Int = 3,
  val lastTakenTimestamp: String = "",
  val updatedAt: Long = 0L
)

@Serializable
data class Consultation(
  val id: String = newId(),
  val userId: String = "",
  val childId: String = "",
  val date: String = "",
  val healthFacility: String = "",
  val doctorName: String = "",
  val specialty: String = "Pediatria",
  val reason: String = "",
  val diagnosis: String = "",
  val treatmentPlan: String = "",
  val returnDate: String = "",
  val notes: String = "",
  val updatedAt: Long = 0L
)

@Serializable
data class ClinicalExam(
  val id: String = newId(),
  val userId: String = "",
  val childId: String = "",
  val title: String = "",
  val category: String = "LABORATORY", // LABORATORY, IMAGING, CARDIOLOGY, OTHER
  val date: String = "",
  val facility: String = "",
  val resultSummary: String = "",
  val isAbnormal: Boolean = false,
  val notes: String = "",
  val updatedAt: Long = 0L
)

@Serializable
data class ClinicalDiaryEntry(
  val id: String = newId(),
  val childId: String = "",
  val vaccineId: String = "",
  val vaccineName: String = "",
  val date: String = "", // YYYY-MM-DD
  val time: String = "", // HH:mm
  val temperature: Double = 0.0,
  val symptoms: List<String> = emptyList(),
  val severity: String = "LEVE", // LEVE, MODERADA, GRAVE
  val actionTaken: String = "",
  val notes: String = "",
  val createdAt: Long = nowMillis()
)

@Serializable
data class HealthGoal(
  val id: String = newId(),
  val userId: String = "",
  val childId: String = "",
  val hydrationTargetMl: Int = 1200,
  val hydrationCurrentMl: Int = 0,
  val hydrationIntervalHours: Int = 2,
  val activityTargetMinutes: Int = 60,
  val activityCurrentMinutes: Int = 0,
  val streakDays: Int = 0,
  val lastUpdatedDate: String = "",
  val updatedAt: Long = 0L
)

@Serializable
data class DoctorContact(
  val id: String = newId(),
  val userId: String = "",
  val name: String = "",
  val specialty: String = "",
  val phoneNumber: String = "",
  val email: String = "",
  val facility: String = "",
  val notes: String = "",
  val updatedAt: Long = 0L
)

@Serializable
data class AccessShare(
  val id: String = newId(),
  val userId: String = "",
  val childId: String = "",
  val professionalTitle: String = "",
  val allowedModules: String = "vacinas,crescimento,consultas,medicacao,emergencia",
  val durationLabel: String = "24h",
  val validUntil: String = "",
  val active: Boolean = true,
  /** Código completo só é conhecido no momento da criação; depois guarda-se apenas uma pista. */
  val tokenCode: String = "",
  val expiresAt: Long = 0L,
  val accessCount: Int = 0,
  val updatedAt: Long = 0L
)

@Serializable
enum class UserRole(
  val titlePt: String,
  val shortLabel: String,
  val descriptionPt: String,
  val canRegisterChild: Boolean,
  val canEditChild: Boolean,
  val canAddConsultation: Boolean,
  val canAdministerVaccine: Boolean,
  val canAddGrowth: Boolean,
  val canManageConsentsAndSettings: Boolean
) {
  PARENT(
    titlePt = "Pai / Mãe",
    shortLabel = "Pais",
    descriptionPt = "Registar filhos, consultar todo o histórico, gerir documentos e consentimentos.",
    canRegisterChild = true,
    canEditChild = true,
    canAddConsultation = true,
    canAdministerVaccine = true,
    canAddGrowth = true,
    canManageConsentsAndSettings = true
  ),
  GUARDIAN(
    titlePt = "Encarregado de Educação",
    shortLabel = "Encarregado",
    descriptionPt = "Acesso autorizado ao acompanhamento diário, vacinas e consultas permitidas.",
    canRegisterChild = false,
    canEditChild = false,
    canAddConsultation = false,
    canAdministerVaccine = false,
    canAddGrowth = true,
    canManageConsentsAndSettings = false
  ),
  PEDIATRICIAN(
    titlePt = "Médico Pediatra",
    shortLabel = "Pediatra",
    descriptionPt = "Consultar registos autorizados, registar consultas, diagnósticos e prescrições.",
    canRegisterChild = false,
    canEditChild = false,
    canAddConsultation = true,
    canAdministerVaccine = true,
    canAddGrowth = true,
    canManageConsentsAndSettings = false
  ),
  NURSE(
    titlePt = "Enfermeiro(a)",
    shortLabel = "Enfermeiro",
    descriptionPt = "Registar vacinas administradas no Cartão de Saúde e medições de crescimento.",
    canRegisterChild = false,
    canEditChild = false,
    canAddConsultation = false,
    canAdministerVaccine = true,
    canAddGrowth = true,
    canManageConsentsAndSettings = false
  ),
  ADMIN(
    titlePt = "Administrador",
    shortLabel = "Admin",
    descriptionPt = "Gerir configurações da aplicação, perfis, permissões, auditoria e consentimentos.",
    canRegisterChild = true,
    canEditChild = true,
    canAddConsultation = false,
    canAdministerVaccine = false,
    canAddGrowth = false,
    canManageConsentsAndSettings = true
  );

  companion object {
    /** Papel atribuído pelo servidor (custom claim "role"); nunca escolhido pelo próprio utilizador. */
    fun fromClaim(value: String?): UserRole = when (value?.lowercase()) {
      "pediatrician" -> PEDIATRICIAN
      "nurse" -> NURSE
      "admin" -> ADMIN
      else -> PARENT
    }
  }
}

@Serializable
data class AuditLogEntry(
  val id: String = newId(),
  val actorName: String = "Encarregado",
  val actorRole: String = UserRole.PARENT.titlePt,
  val action: String = "",
  val targetChildId: String = "",
  val timestampLabel: String = "",
  val details: String = ""
)

@Serializable
data class ConsentSetting(
  val id: String,
  val title: String,
  val description: String,
  val granted: Boolean,
  val updatedAtLabel: String
)

@Serializable
enum class NotificationSeverity {
  URGENT, INFO, SYNC
}

@Serializable
data class AppNotificationItem(
  val id: String,
  val title: String,
  val body: String,
  val dateLabel: String,
  val severity: NotificationSeverity,
  val targetArea: String // "VACCINES", "RECORDS", "GROWTH", "SYNC"
)

@Serializable
data class DevelopmentalMilestone(
  val id: String = newId(),
  val childId: String = "",
  val domain: String = "MOTOR", // MOTOR, LANGUAGE, COGNITIVE, SOCIAL, EMOTIONAL
  val title: String = "",
  val targetAgeMonths: Int = 6,
  val achieved: Boolean = false,
  val achievedDate: String = "",
  val observerName: String = "Encarregado",
  val observerRole: String = "Pai / Mãe",
  val notes: String = ""
)

@Serializable
data class BabyRoutineEntry(
  val id: String = newId(),
  val childId: String = "",
  val category: String = "SLEEP", // SLEEP, FEEDING, BREASTFEEDING, FOOD_INTRO, DENTAL, VISION_HEARING
  val title: String = "",
  val detail: String = "",
  val date: String = "",
  val time: String = "",
  val reactionNotes: String = "",
  val authorName: String = ""
)

@Serializable
data class ClinicalHistoryEvent(
  val id: String = newId(),
  val childId: String = "",
  val type: String = "ALLERGY", // ALLERGY, CHRONIC, HOSPITALIZATION, SURGERY, INTOLERANCE
  val title: String = "",
  val date: String = "",
  val facilityOrDoctor: String = "",
  val severity: String = "MODERADA", // LEVE, MODERADA, GRAVE
  val notes: String = "",
  val verifiedBy: String = "Registo Familiar"
)

@Serializable
data class ClinicalAttachment(
  val id: String = newId(),
  val childId: String = "",
  val title: String = "",
  val category: String = "EXAME", // EXAME, RECEITA, CARTAO, DOCUMENTO
  val date: String = "",
  /** Identificador do ficheiro cifrado no armazenamento privado da app. */
  val uriString: String = "",
  val notes: String = ""
)

@Serializable
enum class FacilitySector(val labelPt: String) {
  PUBLIC("Público"),
  PRIVATE("Privado"),
  CONVENTIONED("Convencionado")
}

@Serializable
enum class FacilityVerificationStatus(val labelPt: String) {
  VERIFIED("Informação verificada"),
  PENDING_VALIDATION("Pendente de validação"),
  OUTDATED("Informação desactualizada"),
  INACTIVE("Unidade inactiva")
}

@Serializable
data class VaccinationSessionInfo(
  val id: String = newId(),
  val vaccineNameOrCode: String = "",
  val daysLabel: String = "",
  val hoursLabel: String = "",
  val campaignNote: String = "",
  val requiresStockConfirmation: Boolean = true
)

@Serializable
data class IncorrectInfoReport(
  val id: String = newId(),
  val facilityId: String = "",
  val facilityName: String = "",
  val fieldReported: String = "",
  val details: String = "",
  val reporterRole: String = "Pai / Mãe",
  val timestampLabel: String = "",
  val status: String = "PENDENTE_REVISAO"
)

@Serializable
data class HealthDirectoryFacility(
  val id: String = newId(),
  val name: String = "",
  val category: String = "CLINIC", // VACCINATION_POST, HEALTH_CENTER, CLINIC, HOSPITAL, PEDIATRIC_EMERGENCY, PEDIATRICIAN, LAB, PHARMACY
  val establishmentTypeLabel: String = "",
  val description: String = "",
  val province: String = "Luanda",
  val municipality: String = "Luanda",
  val neighborhood: String = "",
  val provinceCity: String = "Luanda",
  val address: String = "",
  val latitude: Double = -8.8383,
  val longitude: Double = 13.2344,
  val phone: String = "",
  val altPhone: String = "",
  val whatsapp: String = "",
  val email: String = "",
  val hours: String = "08:00 - 20:00",
  val services: List<String> = emptyList(),
  val hasPediatrics: Boolean = true,
  val hasPediatricEmergency: Boolean = false,
  val consultationDaysHours: String = "",
  val vaccinationDaysHours: String = "",
  val confirmedVaccines: List<String> = emptyList(),
  val vaccinationSessions: List<VaccinationSessionInfo> = emptyList(),
  val sector: FacilitySector = FacilitySector.PUBLIC,
  val serviceConditions: String = "",
  val lastConfirmedDate: String = "2026-10-10",
  val dataSource: String = "Registo de Referência Crescer+",
  val verificationStatus: FacilityVerificationStatus = FacilityVerificationStatus.VERIFIED,
  val isIllustrative: Boolean = false,
  val verificationNote: String = "",
  val verified: Boolean = true,
  val acceptsInsurance: Boolean = true
)

@Serializable
data class VaccineFacilityMatch(
  val facility: HealthDirectoryFacility,
  val isVaccineConfirmedAtFacility: Boolean,
  val requiresPhoneConfirmation: Boolean,
  val matchingSessionText: String,
  val distanceKm: Double? = null
)

fun calculateDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
  val earthRadiusKm = 6371.0
  val dLat = toRadians(lat2 - lat1)
  val dLon = toRadians(lon2 - lon1)
  val a = sin(dLat / 2).pow(2.0) +
    cos(toRadians(lat1)) * cos(toRadians(lat2)) * sin(dLon / 2).pow(2.0)
  val c = 2 * atan2(sqrt(a), sqrt(1 - a))
  return earthRadiusKm * c
}

fun formatDistanceKm(km: Double): String {
  return if (km < 1.0) {
    "${(km * 1000).toInt()} m"
  } else {
    "${formatDecimal(km, 1)} km"
  }
}

fun filterHealthFacilities(
  facilities: List<HealthDirectoryFacility>,
  query: String = "",
  categoryFilter: String = "ALL",
  serviceFilter: String = "ALL",
  provinceFilter: String = "ALL",
  municipalityFilter: String = "ALL",
  neighborhoodFilter: String = "ALL",
  sectorFilter: String = "ALL",
  favoritesOnly: Boolean = false,
  favoriteIds: Set<String> = emptySet(),
  sortByProximity: Boolean = false,
  userLat: Double? = null,
  userLng: Double? = null,
  includeInactive: Boolean = false
): List<HealthDirectoryFacility> {
  val normalizedQuery = query.trim().lowercase()
  val filtered = facilities.filter { fac ->
    val statusVisible = includeInactive || fac.verificationStatus != FacilityVerificationStatus.INACTIVE
    val matchesQuery = normalizedQuery.isBlank() ||
      fac.name.lowercase().contains(normalizedQuery) ||
      fac.address.lowercase().contains(normalizedQuery) ||
      fac.neighborhood.lowercase().contains(normalizedQuery) ||
      fac.municipality.lowercase().contains(normalizedQuery) ||
      fac.province.lowercase().contains(normalizedQuery) ||
      fac.services.any { it.lowercase().contains(normalizedQuery) } ||
      fac.confirmedVaccines.any { it.lowercase().contains(normalizedQuery) }

    val matchesCategory = when (categoryFilter) {
      "ALL" -> true
      "VACCINATION" -> fac.category == "VACCINATION_POST" || fac.vaccinationDaysHours.isNotBlank() || fac.services.any { it.contains("Vacinação", ignoreCase = true) }
      "HEALTH_CENTER" -> fac.category == "HEALTH_CENTER" || fac.category == "VACCINATION_POST"
      "CLINIC" -> fac.category == "CLINIC" || fac.category == "PEDIATRICIAN"
      "HOSPITAL" -> fac.category == "HOSPITAL"
      "PEDIATRIC_EMERGENCY" -> fac.hasPediatricEmergency || fac.category == "PEDIATRIC_EMERGENCY"
      else -> fac.category == categoryFilter
    }

    val matchesService = when (serviceFilter) {
      "ALL" -> true
      "Vacinação" -> fac.vaccinationDaysHours.isNotBlank() || fac.services.any { it.contains("Vacinação", ignoreCase = true) }
      "Pediatria" -> fac.hasPediatrics || fac.services.any { it.contains("Pediatria", ignoreCase = true) }
      "Urgência pediátrica" -> fac.hasPediatricEmergency || fac.services.any { it.contains("Urgência", ignoreCase = true) }
      else -> fac.services.any { it.equals(serviceFilter, ignoreCase = true) || it.contains(serviceFilter, ignoreCase = true) }
    }

    val matchesProvince = provinceFilter == "ALL" || fac.province.equals(provinceFilter, ignoreCase = true)
    val matchesMunicipality = municipalityFilter == "ALL" || fac.municipality.equals(municipalityFilter, ignoreCase = true)
    val matchesNeighborhood = neighborhoodFilter == "ALL" || fac.neighborhood.equals(neighborhoodFilter, ignoreCase = true)

    val matchesSector = when (sectorFilter) {
      "ALL" -> true
      "PUBLIC" -> fac.sector == FacilitySector.PUBLIC
      "PRIVATE" -> fac.sector == FacilitySector.PRIVATE || fac.sector == FacilitySector.CONVENTIONED
      else -> true
    }

    val matchesFavorites = !favoritesOnly || fac.id in favoriteIds

    statusVisible && matchesQuery && matchesCategory && matchesService &&
      matchesProvince && matchesMunicipality && matchesNeighborhood &&
      matchesSector && matchesFavorites
  }

  return if (sortByProximity && userLat != null && userLng != null) {
    filtered.sortedBy { calculateDistanceKm(userLat, userLng, it.latitude, it.longitude) }
  } else {
    filtered.sortedWith(
      compareBy<HealthDirectoryFacility> {
        when (it.verificationStatus) {
          FacilityVerificationStatus.VERIFIED -> 0
          FacilityVerificationStatus.PENDING_VALIDATION -> 1
          FacilityVerificationStatus.OUTDATED -> 2
          FacilityVerificationStatus.INACTIVE -> 3
        }
      }.thenBy { it.isIllustrative }
    )
  }
}

fun findVaccinationUnitsForVaccine(
  vaccineCodeOrName: String,
  facilities: List<HealthDirectoryFacility>,
  userLat: Double? = null,
  userLng: Double? = null
): List<VaccineFacilityMatch> {
  val needle = vaccineCodeOrName.trim().uppercase()
  val keywords = buildList {
    add(needle)
    when {
      needle.contains("DTP") -> add("DTP")
      needle.contains("PENTA") -> add("PENTA")
      needle.contains("SARAMPO") -> add("SARAMPO")
      needle.contains("BCG") -> add("BCG")
      needle.contains("VOP") || needle.contains("PÓLIO") || needle.contains("POLIO") -> {
        add("VOP")
        add("VPI")
        add("PÓLIO")
      }
      needle.contains("VPI") -> {
        add("VPI")
        add("PÓLIO")
      }
      needle == "FA" || needle.contains("FEBRE AMARELA") -> {
        add("FA")
        add("FEBRE AMARELA")
      }
      needle.contains("HEP") -> add("HEP-B")
      needle.contains("PNEUMO") -> add("PNEUMO")
      needle.contains("ROTA") -> add("ROTA")
      needle.contains("MEN") -> add("MEN")
      needle.contains("VIT") -> add("VIT-A")
    }
  }.distinct()

  return facilities
    .filter { fac ->
      fac.verificationStatus != FacilityVerificationStatus.INACTIVE &&
        (fac.vaccinationDaysHours.isNotBlank() || fac.vaccinationSessions.isNotEmpty() ||
          fac.services.any { it.contains("Vacinação", ignoreCase = true) })
    }
    .map { fac ->
      val matchedVaccine = fac.confirmedVaccines.any { confirmed ->
        val upperConfirmed = confirmed.uppercase()
        keywords.any { kw -> upperConfirmed.contains(kw) || kw.contains(upperConfirmed) }
      }
      val matchedSession = fac.vaccinationSessions.firstOrNull { sess ->
        val upperSess = sess.vaccineNameOrCode.uppercase()
        keywords.any { kw -> upperSess.contains(kw) || kw.contains(upperSess) }
      }
      val isVerifiedAndConfirmed = fac.verificationStatus == FacilityVerificationStatus.VERIFIED &&
        (matchedVaccine || matchedSession != null) &&
        !fac.isIllustrative

      val sessionDesc = when {
        matchedSession != null -> "${matchedSession.daysLabel} • ${matchedSession.hoursLabel}"
        fac.vaccinationDaysHours.isNotBlank() -> fac.vaccinationDaysHours
        else -> "Confirmar horário de vacinação por telefone"
      }

      val dist = if (userLat != null && userLng != null) {
        calculateDistanceKm(userLat, userLng, fac.latitude, fac.longitude)
      } else null

      VaccineFacilityMatch(
        facility = fac,
        isVaccineConfirmedAtFacility = isVerifiedAndConfirmed,
        requiresPhoneConfirmation = !isVerifiedAndConfirmed || (matchedSession?.requiresStockConfirmation ?: true),
        matchingSessionText = sessionDesc,
        distanceKm = dist
      )
    }
    .sortedWith(
      compareByDescending<VaccineFacilityMatch> { it.isVaccineConfirmedAtFacility }
        .thenBy { if (it.facility.verificationStatus == FacilityVerificationStatus.VERIFIED) 0 else 1 }
        .thenBy { it.distanceKm ?: 9999.0 }
    )
}

@Serializable
data class SubscriptionPlanTier(
  val id: String,
  val tierCode: String, // FAMILIA, PREMIUM, PROFISSIONAL
  val name: String,
  val audience: String,
  val priceLabel: String,
  val badge: String,
  val features: List<String>
)

@Serializable
data class TimelineEventItem(
  val id: String,
  val date: String,
  val category: String, // BIRTH, VACCINE, CONSULTATION, GROWTH, MILESTONE, HISTORY, SPECIALIZED
  val title: String,
  val subtitle: String,
  val badge: String,
  val isUrgent: Boolean = false
)

fun buildChildTimeline(
  child: Child,
  vaccines: List<VaccineRecord>,
  consultations: List<Consultation>,
  growthRecords: List<GrowthRecord>,
  milestones: List<DevelopmentalMilestone>,
  historyEvents: List<ClinicalHistoryEvent>,
  babyRoutines: List<BabyRoutineEntry>
): List<TimelineEventItem> {
  val events = mutableListOf<TimelineEventItem>()

  events.add(
    TimelineEventItem(
      id = "tl-birth-${child.id}",
      date = child.birthDate,
      category = "BIRTH",
      title = "Nascimento & Registo Inicial (${child.fullName})",
      subtitle = "${child.healthCenter} • Sangue: ${child.bloodType}",
      badge = "Nascimento"
    )
  )

  vaccines.filter { it.status == "COMPLETED" || it.status == "OVERDUE" }.forEach { vac ->
    val isOverdue = vac.status == "OVERDUE"
    events.add(
      TimelineEventItem(
        id = "tl-vac-${vac.id}",
        date = vac.administeredDate.ifBlank { vac.scheduledDate.ifBlank { child.birthDate } },
        category = "VACCINE",
        title = "${vac.vaccineName} (${vac.doseLabel})",
        subtitle = if (isOverdue) "Vacina em atraso no Cartão PAV" else "Posto: ${vac.healthPost} • Lote: ${vac.batchNumber.ifBlank { "PAV" }}",
        badge = if (isOverdue) "Atraso" else "Vacina PAV",
        isUrgent = isOverdue
      )
    )
  }

  consultations.forEach { cons ->
    events.add(
      TimelineEventItem(
        id = "tl-cons-${cons.id}",
        date = cons.date,
        category = "CONSULTATION",
        title = "Consulta: ${cons.specialty} (${cons.doctorName})",
        subtitle = "${cons.healthFacility} • ${cons.reason}",
        badge = "Consulta"
      )
    )
  }

  growthRecords.forEach { g ->
    events.add(
      TimelineEventItem(
        id = "tl-growth-${g.id}",
        date = g.date,
        category = "GROWTH",
        title = "Crescimento aos ${g.ageMonths}m: ${g.weightKg} kg • ${g.heightCm} cm",
        subtitle = g.notes.ifBlank { "Monitorização OMS (${g.nutritionalStatus})" },
        badge = "Antropometria"
      )
    )
  }

  milestones.filter { it.achieved }.forEach { m ->
    events.add(
      TimelineEventItem(
        id = "tl-mile-${m.id}",
        date = m.achievedDate.ifBlank { child.birthDate },
        category = "MILESTONE",
        title = "Marco: ${m.title}",
        subtitle = "${m.domain} • Observado por ${m.observerName}",
        badge = "Desenvolvimento"
      )
    )
  }

  historyEvents.forEach { h ->
    events.add(
      TimelineEventItem(
        id = "tl-hist-${h.id}",
        date = h.date,
        category = "HISTORY",
        title = h.title,
        subtitle = "${h.type} • ${h.facilityOrDoctor.ifBlank { h.verifiedBy }}",
        badge = h.severity,
        isUrgent = h.severity.equals("GRAVE", ignoreCase = true)
      )
    )
  }

  babyRoutines.filter { it.category == "DENTAL" || it.category == "VISION_HEARING" }.forEach { r ->
    events.add(
      TimelineEventItem(
        id = "tl-spec-${r.id}",
        date = r.date,
        category = "SPECIALIZED",
        title = r.title,
        subtitle = r.detail,
        badge = if (r.category == "DENTAL") "Saúde Oral" else "Visão/Audição"
      )
    )
  }

  return events.sortedByDescending { it.date }
}

