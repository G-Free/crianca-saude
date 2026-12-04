package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

@Keep
@IgnoreExtraProperties
data class Child(
  val id: String = UUID.randomUUID().toString(),
  val userId: String = "",
  val fullName: String = "",
  val birthDate: String = "2024-07-15", // YYYY-MM-DD
  val gender: String = "M", // "M" or "F"
  val bloodType: String = "O+",
  val allergies: String = "Nenhuma alergia conhecida",
  val chronicConditions: String = "Nenhuma doença crónica registada",
  val emergencyContactName: String = "Mãe (Teresa Paulo)",
  val emergencyContactPhone: String = "+244923456789",
  val secondaryContactName: String = "Pai (Mateus Paulo)",
  val secondaryContactPhone: String = "+244912345678",
  val healthCenter: String = "Centro de Saúde do Rangel (Luanda)",
  val photoUri: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VaccineRecord(
  val id: String = UUID.randomUUID().toString(),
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
  val healthPost: String = "Centro de Saúde do Rangel",
  val vaccinatorName: String = "",
  val notes: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GrowthRecord(
  val id: String = UUID.randomUUID().toString(),
  val userId: String = "",
  val childId: String = "",
  val date: String = "",
  val ageMonths: Int = 0,
  val weightKg: Double = 0.0,
  val heightCm: Double = 0.0,
  val headCircumferenceCm: Double = 0.0,
  val nutritionalStatus: String = "EUTROPHIC", // EUTROPHIC, UNDERWEIGHT, OVERWEIGHT, RISK
  val notes: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Medication(
  val id: String = UUID.randomUUID().toString(),
  val userId: String = "",
  val childId: String = "",
  val name: String = "",
  val dosage: String = "",
  val frequencyHours: Int = 8,
  val startDate: String = "",
  val durationDays: Int = 7,
  val instructions: String = "",
  val active: Boolean = true,
  val nextDoseTime: String = "14:00",
  val dosesTakenToday: Int = 0,
  val totalDosesToday: Int = 3,
  val lastTakenTimestamp: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Consultation(
  val id: String = UUID.randomUUID().toString(),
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
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ClinicalExam(
  val id: String = UUID.randomUUID().toString(),
  val userId: String = "",
  val childId: String = "",
  val title: String = "",
  val category: String = "LABORATORY", // LABORATORY, IMAGING, CARDIOLOGY, OTHER
  val date: String = "",
  val facility: String = "",
  val resultSummary: String = "",
  @get:PropertyName("isAbnormal")
  @PropertyName("isAbnormal")
  val isAbnormal: Boolean = false,
  val notes: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ClinicalDiaryEntry(
  val id: String = UUID.randomUUID().toString(),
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
  val createdAt: Long = System.currentTimeMillis()
)

@Keep
@IgnoreExtraProperties
data class HealthGoal(
  val id: String = UUID.randomUUID().toString(),
  val userId: String = "",
  val childId: String = "",
  val hydrationTargetMl: Int = 1200,
  val hydrationCurrentMl: Int = 600,
  val hydrationIntervalHours: Int = 2,
  val activityTargetMinutes: Int = 60,
  val activityCurrentMinutes: Int = 30,
  val streakDays: Int = 5,
  val lastUpdatedDate: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DoctorContact(
  val id: String = UUID.randomUUID().toString(),
  val userId: String = "",
  val name: String = "",
  val specialty: String = "",
  val phoneNumber: String = "",
  val email: String = "",
  val facility: String = "",
  val notes: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AccessShare(
  val id: String = UUID.randomUUID().toString(),
  val userId: String = "",
  val childId: String = "",
  val professionalTitle: String = "Dr. Pediatra",
  val allowedModules: String = "vacinas,crescimento,consultas,medicacao,emergencia",
  val durationLabel: String = "24h",
  val validUntil: String = "",
  val active: Boolean = true,
  val tokenCode: String = "CS-8924",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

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
  )
}

@Keep
data class AuditLogEntry(
  val id: String = UUID.randomUUID().toString(),
  val actorName: String = "Encarregado",
  val actorRole: String = UserRole.PARENT.titlePt,
  val action: String = "",
  val targetChildId: String = "",
  val timestampLabel: String = "",
  val details: String = ""
)

@Keep
data class ConsentSetting(
  val id: String,
  val title: String,
  val description: String,
  val granted: Boolean,
  val updatedAtLabel: String
)

enum class NotificationSeverity {
  URGENT, INFO, SYNC
}

data class AppNotificationItem(
  val id: String,
  val title: String,
  val body: String,
  val dateLabel: String,
  val severity: NotificationSeverity,
  val targetArea: String // "VACCINES", "RECORDS", "GROWTH", "SYNC"
)

@Keep
data class DevelopmentalMilestone(
  val id: String = UUID.randomUUID().toString(),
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

@Keep
data class BabyRoutineEntry(
  val id: String = UUID.randomUUID().toString(),
  val childId: String = "",
  val category: String = "SLEEP", // SLEEP, FEEDING, BREASTFEEDING, FOOD_INTRO, DENTAL, VISION_HEARING
  val title: String = "",
  val detail: String = "",
  val date: String = "2026-10-15",
  val time: String = "09:00",
  val reactionNotes: String = "",
  val authorName: String = "Mãe"
)

@Keep
data class ClinicalHistoryEvent(
  val id: String = UUID.randomUUID().toString(),
  val childId: String = "",
  val type: String = "ALLERGY", // ALLERGY, CHRONIC, HOSPITALIZATION, SURGERY, INTOLERANCE
  val title: String = "",
  val date: String = "2026-01-01",
  val facilityOrDoctor: String = "",
  val severity: String = "MODERADA", // LEVE, MODERADA, GRAVE
  val notes: String = "",
  val verifiedBy: String = "Registo Familiar"
)

@Keep
data class ClinicalAttachment(
  val id: String = UUID.randomUUID().toString(),
  val childId: String = "",
  val title: String = "",
  val category: String = "EXAME", // EXAME, RECEITA, CARTAO, DOCUMENTO
  val date: String = "2026-10-15",
  val uriString: String = "",
  val notes: String = ""
)

enum class FacilitySector(val labelPt: String) {
  PUBLIC("Público"),
  PRIVATE("Privado"),
  CONVENTIONED("Convencionado")
}

enum class FacilityVerificationStatus(val labelPt: String) {
  VERIFIED("Informação verificada"),
  PENDING_VALIDATION("Pendente de validação"),
  OUTDATED("Informação desactualizada"),
  INACTIVE("Unidade inactiva")
}

@Keep
data class VaccinationSessionInfo(
  val id: String = UUID.randomUUID().toString(),
  val vaccineNameOrCode: String = "",
  val daysLabel: String = "",
  val hoursLabel: String = "",
  val campaignNote: String = "",
  val requiresStockConfirmation: Boolean = true
)

@Keep
data class IncorrectInfoReport(
  val id: String = UUID.randomUUID().toString(),
  val facilityId: String = "",
  val facilityName: String = "",
  val fieldReported: String = "",
  val details: String = "",
  val reporterRole: String = "Pai / Mãe",
  val timestampLabel: String = "",
  val status: String = "PENDENTE_REVISAO"
)

@Keep
data class HealthDirectoryFacility(
  val id: String = UUID.randomUUID().toString(),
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

@Keep
data class VaccineFacilityMatch(
  val facility: HealthDirectoryFacility,
  val isVaccineConfirmedAtFacility: Boolean,
  val requiresPhoneConfirmation: Boolean,
  val matchingSessionText: String,
  val distanceKm: Double? = null
)

fun calculateDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
  val earthRadiusKm = 6371.0
  val dLat = Math.toRadians(lat2 - lat1)
  val dLon = Math.toRadians(lon2 - lon1)
  val a = sin(dLat / 2).pow(2.0) +
    cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
  val c = 2 * atan2(sqrt(a), sqrt(1 - a))
  return earthRadiusKm * c
}

fun formatDistanceKm(km: Double): String {
  return if (km < 1.0) {
    "${(km * 1000).toInt()} m"
  } else {
    String.format(java.util.Locale.US, "%.1f km", km)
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

@Keep
data class SubscriptionPlanTier(
  val id: String,
  val tierCode: String, // FAMILIA, PREMIUM, PROFISSIONAL
  val name: String,
  val audience: String,
  val priceLabel: String,
  val badge: String,
  val features: List<String>
)

@Keep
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

object SeedDataAngola {
  val DEFAULT_CHILD_KAFUXI = Child(
    id = "kafuxi-paulo-id",
    fullName = "Kafuxi Paulo",
    birthDate = "2024-07-15",
    gender = "M",
    bloodType = "O+",
    allergies = "Penicilina (reação cutânea grave)",
    chronicConditions = "Nenhuma doença crónica conhecida",
    emergencyContactName = "Teresa Paulo (Mãe)",
    emergencyContactPhone = "+244 923 112 233",
    secondaryContactName = "Mateus Paulo (Pai)",
    secondaryContactPhone = "+244 912 445 566",
    healthCenter = "Centro de Saúde do Rangel (Luanda)"
  )

  val DEFAULT_CHILD_NZOLA = Child(
    id = "nzola-paulo-id",
    fullName = "Nzola Paulo",
    birthDate = "2026-05-10",
    gender = "F",
    bloodType = "A+",
    allergies = "Nenhuma conhecida",
    chronicConditions = "Prematuridade ligeira (36 semanas)",
    emergencyContactName = "Teresa Paulo (Mãe)",
    emergencyContactPhone = "+244 923 112 233",
    secondaryContactName = "Mateus Paulo (Pai)",
    secondaryContactPhone = "+244 912 445 566",
    healthCenter = "Centro Materno Infantil da Maianga"
  )

  fun calculateScheduledDate(birthDate: String, ageMonths: Int): String {
    return try {
      val parts = birthDate.split("-")
      if (parts.size == 3) {
        val y = parts[0].toInt()
        val m = parts[1].toInt()
        val d = parts[2].toInt()
        val totalMonths = (y * 12 + (m - 1)) + ageMonths
        val newY = totalMonths / 12
        val newM = (totalMonths % 12) + 1
        String.format(java.util.Locale.US, "%04d-%02d-%02d", newY, newM, d.coerceAtMost(28))
      } else {
        "2026-10-15"
      }
    } catch (e: Exception) {
      "2026-10-15"
    }
  }

  fun getPavAngolaSchedule(childId: String, birthDate: String = ""): List<VaccineRecord> {
    val isKafuxi = childId == DEFAULT_CHILD_KAFUXI.id
    val effectiveBirthDate = when {
      birthDate.isNotBlank() -> birthDate
      isKafuxi -> DEFAULT_CHILD_KAFUXI.birthDate
      else -> DEFAULT_CHILD_NZOLA.birthDate
    }
    val rawList = listOf(
      VaccineRecord(
        id = "vac-bcg-$childId",
        childId = childId,
        vaccineCode = "BCG",
        vaccineName = "BCG (Tuberculose)",
        doseLabel = "Dose Única",
        targetAgeMonths = 0,
        status = "COMPLETED",
        administeredDate = if (isKafuxi) "2024-07-16" else "2026-05-11",
        batchNumber = "BCG-AO-9921",
        healthPost = "Maternidade Lucrécia Paim",
        vaccinatorName = "Enf. Graça Silva"
      ),
      VaccineRecord(
        id = "vac-hepb-$childId",
        childId = childId,
        vaccineCode = "HEP-B 0",
        vaccineName = "Hepatite B (Ao Nascer)",
        doseLabel = "Dose ao Nascer (0 M)",
        targetAgeMonths = 0,
        status = "COMPLETED",
        administeredDate = if (isKafuxi) "2024-10-24" else "2026-05-11",
        batchNumber = "HEP-B-24",
        healthPost = "Clínica General Katondo",
        vaccinatorName = "Área de Vacinação CG Katondo"
      ),
      VaccineRecord(
        id = "vac-vop0-$childId",
        childId = childId,
        vaccineCode = "VOP 0",
        vaccineName = "Pólio Oral (VOP 0)",
        doseLabel = "Dose ao Nascer (0 M)",
        targetAgeMonths = 0,
        status = "COMPLETED",
        administeredDate = if (isKafuxi) "2024-10-24" else "2026-05-11",
        batchNumber = "POL-2024-01",
        healthPost = "Clínica General Katondo",
        vaccinatorName = "Área de Vacinação CG Katondo"
      ),
      VaccineRecord(
        id = "vac-penta1-$childId",
        childId = childId,
        vaccineCode = "PENTA 1",
        vaccineName = "Pentavalente 1 (DTP-HepB-Hib)",
        doseLabel = "1ª Dose (2 M)",
        targetAgeMonths = 2,
        status = "COMPLETED",
        administeredDate = if (isKafuxi) "2025-02-06" else "2026-07-28",
        batchNumber = "PEN-441-A",
        healthPost = "Clínica General Katondo",
        vaccinatorName = "Área de Vacinação CG Katondo"
      ),
      VaccineRecord(
        id = "vac-pneumo1-$childId",
        childId = childId,
        vaccineCode = "PNEUMO 1",
        vaccineName = "Pneumocócica 1",
        doseLabel = "1ª Dose (2 M)",
        targetAgeMonths = 2,
        status = "COMPLETED",
        administeredDate = if (isKafuxi) "2025-02-06" else "2026-07-28",
        batchNumber = "PCV-13-88",
        healthPost = "Clínica General Katondo",
        vaccinatorName = "Área de Vacinação CG Katondo"
      ),
      VaccineRecord(
        id = "vac-vop1-$childId",
        childId = childId,
        vaccineCode = "VOP 1",
        vaccineName = "Pólio Oral (VOP 1)",
        doseLabel = "1ª Dose (2 M)",
        targetAgeMonths = 2,
        status = "COMPLETED",
        administeredDate = if (isKafuxi) "2025-02-06" else "2026-07-28",
        batchNumber = "POL-883",
        healthPost = "Clínica General Katondo",
        vaccinatorName = "Área de Vacinação CG Katondo"
      ),
      VaccineRecord(
        id = "vac-rota1-$childId",
        childId = childId,
        vaccineCode = "ROTA 1",
        vaccineName = "Rotavírus 1",
        doseLabel = "1ª Dose (2 M)",
        targetAgeMonths = 2,
        status = "COMPLETED",
        administeredDate = if (isKafuxi) "2025-02-06" else "2026-07-28",
        batchNumber = "ROTA-339",
        healthPost = "Clínica General Katondo",
        vaccinatorName = "Área de Vacinação CG Katondo"
      ),
      VaccineRecord(
        id = "vac-menc-$childId",
        childId = childId,
        vaccineCode = "MEN C",
        vaccineName = "Meningocócica C",
        doseLabel = "Dose Única (3 M)",
        targetAgeMonths = 3,
        status = if (isKafuxi) "COMPLETED" else "UPCOMING",
        administeredDate = if (isKafuxi) "2025-03-10" else "",
        batchNumber = if (isKafuxi) "MC-901" else "",
        healthPost = "Clínica General Katondo",
        vaccinatorName = "Área de Vacinação CG Katondo"
      ),
      VaccineRecord(
        id = "vac-menb-$childId",
        childId = childId,
        vaccineCode = "MEN B",
        vaccineName = "Meningocócica B",
        doseLabel = "1ª Dose (3 M)",
        targetAgeMonths = 3,
        status = if (isKafuxi) "COMPLETED" else "UPCOMING",
        administeredDate = if (isKafuxi) "2025-03-10" else "",
        batchNumber = if (isKafuxi) "MB-112" else "",
        healthPost = "Clínica General Katondo",
        vaccinatorName = "Área de Vacinação CG Katondo"
      ),
      VaccineRecord(
        id = "vac-penta2-$childId",
        childId = childId,
        vaccineCode = "PENTA 2",
        vaccineName = "Pentavalente 2",
        doseLabel = "2ª Dose (4 M)",
        targetAgeMonths = 4,
        status = "COMPLETED",
        administeredDate = if (isKafuxi) "2025-06-06" else "2026-09-10",
        batchNumber = if (isKafuxi) "JXM04702 (exp 12.26)" else "PEN-701",
        healthPost = "Clínica General Katondo",
        vaccinatorName = "Área de Vacinação CG Katondo"
      ),
      VaccineRecord(
        id = "vac-pneumo2-$childId",
        childId = childId,
        vaccineCode = "PNEUMO 2",
        vaccineName = "Pneumocócica 2",
        doseLabel = "2ª Dose (4 M)",
        targetAgeMonths = 4,
        status = "COMPLETED",
        administeredDate = if (isKafuxi) "2025-06-06" else "2026-09-10",
        batchNumber = if (isKafuxi) "LK8066 (exp 04.27)" else "LK-902",
        healthPost = "Clínica General Katondo",
        vaccinatorName = "Área de Vacinação CG Katondo"
      ),
      VaccineRecord(
        id = "vac-vop2-$childId",
        childId = childId,
        vaccineCode = "VOP 2",
        vaccineName = "Pólio Oral (VOP 2)",
        doseLabel = "2ª Dose (4 M)",
        targetAgeMonths = 4,
        status = "COMPLETED",
        administeredDate = if (isKafuxi) "2025-06-06" else "2026-09-10",
        batchNumber = if (isKafuxi) "18040169 (exp 09.26)" else "POL-99",
        healthPost = "Clínica General Katondo",
        vaccinatorName = "Área de Vacinação CG Katondo"
      ),
      VaccineRecord(
        id = "vac-vpi4m-$childId",
        childId = childId,
        vaccineCode = "VPI",
        vaccineName = "Pólio Injectável (VPI)",
        doseLabel = "Dose 4 Meses (4 M)",
        targetAgeMonths = 4,
        status = "COMPLETED",
        administeredDate = if (isKafuxi) "2025-06-06" else "2026-09-10",
        batchNumber = if (isKafuxi) "IPV24716 (exp 04.27)" else "IPV-10",
        healthPost = "Clínica General Katondo",
        vaccinatorName = "Área de Vacinação CG Katondo"
      ),
      VaccineRecord(
        id = "vac-rota2-$childId",
        childId = childId,
        vaccineCode = "ROTA 2",
        vaccineName = "Rotavírus 2",
        doseLabel = "2ª Dose (4 M)",
        targetAgeMonths = 4,
        status = "COMPLETED",
        administeredDate = if (isKafuxi) "2025-06-06" else "2026-09-10",
        batchNumber = if (isKafuxi) "AROLE150AA (exp 04.26)" else "ROT-20",
        healthPost = "Clínica General Katondo",
        vaccinatorName = "Área de Vacinação CG Katondo"
      ),
      VaccineRecord(
        id = "vac-penta3-$childId",
        childId = childId,
        vaccineCode = "PENTA 3",
        vaccineName = "Pentavalente 3",
        doseLabel = "3ª Dose (14 semanas)",
        targetAgeMonths = 3,
        status = if (isKafuxi) "COMPLETED" else "UPCOMING",
        administeredDate = if (isKafuxi) "2024-11-06" else "",
        batchNumber = if (isKafuxi) "PEN-701-C" else "",
        healthPost = "Centro de Saúde do Rangel"
      ),
      VaccineRecord(
        id = "vac-vpi-$childId",
        childId = childId,
        vaccineCode = "VPI",
        vaccineName = "Pólio Injectável (VPI)",
        doseLabel = "Dose Única (14 semanas)",
        targetAgeMonths = 3,
        status = if (isKafuxi) "COMPLETED" else "UPCOMING",
        administeredDate = if (isKafuxi) "2024-11-06" else "",
        batchNumber = if (isKafuxi) "VPI-002" else "",
        healthPost = "Centro de Saúde do Rangel"
      ),
      VaccineRecord(
        id = "vac-vita6m-$childId",
        childId = childId,
        vaccineCode = "VIT-A 1",
        vaccineName = "Vitamina A (100.000 UI)",
        doseLabel = "1ª Dose (6 meses)",
        targetAgeMonths = 6,
        status = if (isKafuxi) "COMPLETED" else "UPCOMING",
        administeredDate = if (isKafuxi) "2025-01-20" else "",
        healthPost = "Centro de Saúde do Rangel"
      ),
      VaccineRecord(
        id = "vac-sarampo1-$childId",
        childId = childId,
        vaccineCode = "SARAMPO 1",
        vaccineName = "Sarampo e Rubéola 1",
        doseLabel = "1ª Dose (9 meses)",
        targetAgeMonths = 9,
        status = if (isKafuxi) "COMPLETED" else "UPCOMING",
        administeredDate = if (isKafuxi) "2025-04-18" else "",
        batchNumber = if (isKafuxi) "SAR-882" else "",
        healthPost = "Centro de Saúde do Rangel"
      ),
      VaccineRecord(
        id = "vac-febre-amarela-$childId",
        childId = childId,
        vaccineCode = "FA",
        vaccineName = "Febre Amarela",
        doseLabel = "Dose Única (9 meses)",
        targetAgeMonths = 9,
        status = if (isKafuxi) "COMPLETED" else "UPCOMING",
        administeredDate = if (isKafuxi) "2025-04-18" else "",
        batchNumber = if (isKafuxi) "FA-AO-10" else "",
        healthPost = "Centro de Saúde do Rangel"
      ),
      VaccineRecord(
        id = "vac-sarampo2-$childId",
        childId = childId,
        vaccineCode = "SARAMPO 2",
        vaccineName = "Sarampo 2 (Reforço)",
        doseLabel = "Reforço (15 meses)",
        targetAgeMonths = 15,
        status = if (isKafuxi) "COMPLETED" else "UPCOMING",
        administeredDate = if (isKafuxi) "2025-10-22" else "",
        batchNumber = if (isKafuxi) "SAR-909" else "",
        healthPost = "Centro de Saúde do Rangel"
      ),
      VaccineRecord(
        id = "vac-dtp-reforco-$childId",
        childId = childId,
        vaccineCode = "DTP Reforço",
        vaccineName = "DTP 1º Reforço",
        doseLabel = "Reforço (18 meses)",
        targetAgeMonths = 18,
        status = if (isKafuxi) "OVERDUE" else "UPCOMING",
        administeredDate = "",
        notes = if (isKafuxi) "Pendente de comparência ao centro" else ""
      )
    )
    return rawList.map { vac ->
      if (vac.scheduledDate.isBlank()) {
        vac.copy(scheduledDate = calculateScheduledDate(effectiveBirthDate, vac.targetAgeMonths))
      } else vac
    }
  }

  fun getGrowthRecords(childId: String): List<GrowthRecord> {
    return if (childId == DEFAULT_CHILD_KAFUXI.id) {
      listOf(
        GrowthRecord(id = "g-0", childId = childId, date = "2024-07-15", ageMonths = 0, weightKg = 3.4, heightCm = 50.0, headCircumferenceCm = 35.0, nutritionalStatus = "EUTROPHIC", notes = "Nascimento a termo"),
        GrowthRecord(id = "g-1", childId = childId, date = "2024-09-15", ageMonths = 2, weightKg = 5.6, heightCm = 58.2, headCircumferenceCm = 39.0, nutritionalStatus = "EUTROPHIC", notes = "Aleitamento materno exclusivo"),
        GrowthRecord(id = "g-2", childId = childId, date = "2025-01-15", ageMonths = 6, weightKg = 7.9, heightCm = 67.5, headCircumferenceCm = 43.0, nutritionalStatus = "EUTROPHIC", notes = "Início de alimentação complementar (fuba enriquecida)"),
        GrowthRecord(id = "g-3", childId = childId, date = "2025-07-15", ageMonths = 12, weightKg = 9.8, heightCm = 76.0, headCircumferenceCm = 46.0, nutritionalStatus = "EUTROPHIC", notes = "1 ano de idade, boa tolerância alimentar"),
        GrowthRecord(id = "g-4", childId = childId, date = "2026-01-15", ageMonths = 18, weightKg = 11.2, heightCm = 83.0, headCircumferenceCm = 47.5, nutritionalStatus = "EUTROPHIC", notes = "Desenvolvimento motor e cognitivo excelente"),
        GrowthRecord(id = "g-5", childId = childId, date = "2026-07-15", ageMonths = 24, weightKg = 12.4, heightCm = 87.5, headCircumferenceCm = 48.5, nutritionalStatus = "EUTROPHIC", notes = "2 anos completos, peso eutrófico dentro do percentil 50 da OMS")
      )
    } else {
      listOf(
        GrowthRecord(id = "g-nz-0", childId = childId, date = "2026-05-10", ageMonths = 0, weightKg = 3.1, heightCm = 49.0, headCircumferenceCm = 34.5, nutritionalStatus = "EUTROPHIC", notes = "Parto normal sem complicações"),
        GrowthRecord(id = "g-nz-1", childId = childId, date = "2026-07-10", ageMonths = 2, weightKg = 5.1, heightCm = 56.5, headCircumferenceCm = 38.0, nutritionalStatus = "EUTROPHIC", notes = "Aleitamento materno exclusivo sob livre demanda"),
        GrowthRecord(id = "g-nz-2", childId = childId, date = "2026-10-10", ageMonths = 5, weightKg = 6.9, heightCm = 64.0, headCircumferenceCm = 42.0, nutritionalStatus = "EUTROPHIC", notes = "Curva de crescimento ascendente e saudável")
      )
    }
  }

  fun getMedications(childId: String): List<Medication> {
    return if (childId == DEFAULT_CHILD_KAFUXI.id) {
      listOf(
        Medication(
          id = "med-1",
          childId = childId,
          name = "Sulfato Ferroso (Xarope)",
          dosage = "5 ml (1 colher de chá)",
          frequencyHours = 8,
          startDate = "2026-10-10",
          durationDays = 30,
          instructions = "Tomar com água ou sumo de laranja; evitar dar com leite.",
          active = true,
          nextDoseTime = "14:00",
          dosesTakenToday = 1,
          totalDosesToday = 3,
          lastTakenTimestamp = "Hoje às 08:00"
        ),
        Medication(
          id = "med-2",
          childId = childId,
          name = "Paracetamol Gotas Pediátrico",
          dosage = "15 gotas (apenas se febre > 38°C)",
          frequencyHours = 6,
          startDate = "2026-10-01",
          durationDays = 5,
          instructions = "Dar se temperatura axilar for superior a 38°C; manter intervalo de 6h.",
          active = false,
          nextDoseTime = "--",
          dosesTakenToday = 0,
          totalDosesToday = 0
        )
      )
    } else {
      listOf(
        Medication(
          id = "med-nz-1",
          childId = childId,
          name = "Vitamina D3 Pediátrica",
          dosage = "2 gotas pela manhã",
          frequencyHours = 24,
          startDate = "2026-05-20",
          durationDays = 180,
          instructions = "Administrar diretamente na boca ou diluído em leite materno.",
          active = true,
          nextDoseTime = "09:00",
          dosesTakenToday = 1,
          totalDosesToday = 1,
          lastTakenTimestamp = "Hoje às 08:30"
        )
      )
    }
  }

  fun getConsultations(childId: String): List<Consultation> {
    return listOf(
      Consultation(
        id = "c-1",
        childId = childId,
        date = "2026-09-18",
        healthFacility = "Centro de Saúde do Rangel",
        doctorName = "Dra. Teresa de Carvalho",
        specialty = "Pediatria",
        reason = "Consulta de rotina de puericultura e vigilância nutricional",
        diagnosis = "Criança eutrófica, bom desenvolvimento psicomotor",
        treatmentPlan = "Manter suplementação de ferro e alimentação variada",
        returnDate = "2026-12-18",
        notes = "Orientada a mãe sobre prevenção de diarreias com água fervida."
      ),
      Consultation(
        id = "c-2",
        childId = childId,
        date = "2026-07-20",
        healthFacility = "Hospital Pediátrico David Bernardino",
        doctorName = "Dr. António Gaspar",
        specialty = "Clínica Geral",
        reason = "Episódio febril pós-vacinal de curta duração",
        diagnosis = "Reação vacinal febril benigna",
        treatmentPlan = "Hidratação oral e Paracetamol se febre",
        returnDate = "Alta clínica"
      )
    )
  }

  fun getClinicalExams(childId: String): List<ClinicalExam> {
    return listOf(
      ClinicalExam(
        id = "ex-1",
        childId = childId,
        title = "Gota Espessa & Teste Rápido de Malária",
        category = "LABORATORY",
        date = "2026-07-20",
        facility = "Laboratório Central David Bernardino",
        resultSummary = "Negativo para Plasmodium falciparum (Ausência de parasitas)",
        isAbnormal = false,
        notes = "Exame de despiste efetuado durante episódio febril."
      ),
      ClinicalExam(
        id = "ex-2",
        childId = childId,
        title = "Hemograma Completo",
        category = "LABORATORY",
        date = "2026-09-18",
        facility = "Centro de Saúde do Rangel",
        resultSummary = "Hemoglobina 11.4 g/dL, Leucócitos 7.800/mm³, Plaquetas normais",
        isAbnormal = false,
        notes = "Perfil hematológico normal sem sinais de anemia."
      )
    )
  }

  val DOCTOR_CONTACTS = listOf(
    DoctorContact(
      id = "doc-1",
      name = "Dra. Teresa de Carvalho",
      specialty = "Pediatra de Família",
      phoneNumber = "+244 923 887 766",
      email = "teresa.carvalho@saude.ao",
      facility = "Centro de Saúde do Rangel",
      notes = "Atendimento às terças e quintas-feiras pela manhã."
    ),
    DoctorContact(
      id = "doc-2",
      name = "Dr. António Gaspar",
      specialty = "Clínico Geral & Urgência",
      phoneNumber = "+244 912 654 321",
      email = "antonio.gaspar@clinica.ao",
      facility = "Hospital Pediátrico David Bernardino",
      notes = "Médico de urgência referenciado."
    ),
    DoctorContact(
      id = "doc-3",
      name = "Dra. Maria de Fátima",
      specialty = "Nutricionista Infantil",
      phoneNumber = "+244 931 998 877",
      email = "maria.fatima@nutri.ao",
      facility = "Clínica Sagrada Esperança",
      notes = "Acompanhamento da introdução de alimentos locais."
    )
  )

  fun getDevelopmentalMilestones(childId: String): List<DevelopmentalMilestone> {
    val achievedEarly = childId == DEFAULT_CHILD_KAFUXI.id
    return listOf(
      DevelopmentalMilestone(
        id = "ms-1-$childId",
        childId = childId,
        domain = "MOTOR",
        title = "Sustentar a cabeça com firmeza em posição vertical",
        targetAgeMonths = 3,
        achieved = true,
        achievedDate = if (achievedEarly) "2024-10-18" else "2026-08-12",
        observerName = "Dra. Teresa de Carvalho",
        observerRole = "Pediatra",
        notes = "Reflexos cervicais simétricos e tónus adequado."
      ),
      DevelopmentalMilestone(
        id = "ms-2-$childId",
        childId = childId,
        domain = "SOCIAL",
        title = "Sorriso social em resposta ao rosto e voz dos pais",
        targetAgeMonths = 2,
        achieved = true,
        achievedDate = if (achievedEarly) "2024-09-12" else "2026-07-08",
        observerName = "Teresa Paulo",
        observerRole = "Mãe",
        notes = "Reage com alegria ao colo materno e canções."
      ),
      DevelopmentalMilestone(
        id = "ms-3-$childId",
        childId = childId,
        domain = "MOTOR",
        title = "Sentar-se sem apoio e transferir objectos entre as mãos",
        targetAgeMonths = 7,
        achieved = achievedEarly,
        achievedDate = if (achievedEarly) "2025-02-20" else "",
        observerName = "Teresa Paulo",
        observerRole = "Mãe",
        notes = if (achievedEarly) "Sentado com estabilidade." else "Em acompanhamento aos 5 meses."
      ),
      DevelopmentalMilestone(
        id = "ms-4-$childId",
        childId = childId,
        domain = "LANGUAGE",
        title = "Pronunciar primeiras palavras com significado (mamã, papá, água)",
        targetAgeMonths = 12,
        achieved = achievedEarly,
        achievedDate = if (achievedEarly) "2025-07-29" else "",
        observerName = "Mateus Paulo",
        observerRole = "Pai",
        notes = if (achievedEarly) "Responde pelo nome e aponta objectos familiares." else ""
      ),
      DevelopmentalMilestone(
        id = "ms-5-$childId",
        childId = childId,
        domain = "COGNITIVE",
        title = "Imitar gestos simples, encaixar blocos e seguir instruções de 1 passo",
        targetAgeMonths = 18,
        achieved = achievedEarly,
        achievedDate = if (achievedEarly) "2026-01-22" else "",
        observerName = "Dra. Teresa de Carvalho",
        observerRole = "Pediatra",
        notes = if (achievedEarly) "Boa curiosidade exploratória." else ""
      ),
      DevelopmentalMilestone(
        id = "ms-6-$childId",
        childId = childId,
        domain = "EMOTIONAL",
        title = "Expressar emoções básicas e brincar em paralelo com outras crianças",
        targetAgeMonths = 24,
        achieved = false,
        achievedDate = "",
        observerName = "Encarregado",
        observerRole = "Pai / Mãe",
        notes = "Observar interacção no parque e creche."
      ),
      DevelopmentalMilestone(
        id = "ms-7-$childId",
        childId = childId,
        domain = "COGNITIVE",
        title = "Prontidão escolar: identificar letras, cores e autonomia de higiene",
        targetAgeMonths = 60,
        achieved = false,
        achievedDate = "",
        observerName = "Encarregado",
        observerRole = "Pai / Mãe",
        notes = "Etapa pré-escolar (5 anos)."
      ),
      DevelopmentalMilestone(
        id = "ms-8-$childId",
        childId = childId,
        domain = "EMOTIONAL",
        title = "Autonomia adolescente & transição para acompanhamento adulto (12–18 anos)",
        targetAgeMonths = 144,
        achieved = false,
        achievedDate = "",
        observerName = "Equipa Clínica",
        observerRole = "Pediatria",
        notes = "Educação para saúde preventiva até os 18 anos."
      )
    )
  }

  fun getBabyRoutineEntries(childId: String): List<BabyRoutineEntry> = listOf(
    BabyRoutineEntry(
      id = "br-1-$childId",
      childId = childId,
      category = "BREASTFEEDING",
      title = "Amamentação & Hidratação",
      detail = "Boa pega bilateral, 18 min, criança tranquila após mamada.",
      date = "2026-10-15",
      time = "07:30",
      reactionNotes = "Sem regurgitação",
      authorName = "Teresa Paulo"
    ),
    BabyRoutineEntry(
      id = "br-2-$childId",
      childId = childId,
      category = "SLEEP",
      title = "Sono Nocturno Contínuo",
      detail = "9h30 de sono nocturno com 1 despertar breve para hidratação.",
      date = "2026-10-15",
      time = "06:45",
      reactionNotes = "Acordou disposta",
      authorName = "Mateus Paulo"
    ),
    BabyRoutineEntry(
      id = "br-3-$childId",
      childId = childId,
      category = "FOOD_INTRO",
      title = "Papa de fuba amarela com ginguba e abóbora",
      detail = "Aceitou 6 colheres de sopa ao almoço sem recusa alimentar.",
      date = "2026-10-14",
      time = "12:15",
      reactionNotes = "Sem alergia cutânea ou vómito nas 24h seguintes",
      authorName = "Teresa Paulo"
    ),
    BabyRoutineEntry(
      id = "br-4-$childId",
      childId = childId,
      category = "DENTAL",
      title = "Erupção de Incisivos & Higiene Oral",
      detail = "4 incisivos superiores e 4 inferiores presentes; escovagem suave 2x/dia.",
      date = "2026-09-25",
      time = "10:00",
      reactionNotes = "Gengivas saudáveis sem cáries",
      authorName = "Dra. Teresa de Carvalho"
    ),
    BabyRoutineEntry(
      id = "br-5-$childId",
      childId = childId,
      category = "VISION_HEARING",
      title = "Rastreio Visual & Auditivo Pediátrico",
      detail = "Teste do reflexo vermelho e resposta auditiva bilateral normais.",
      date = "2026-09-18",
      time = "09:30",
      reactionNotes = "Sem necessidade de óculos ou encaminhamento ORL",
      authorName = "Centro de Saúde do Rangel"
    )
  )

  fun getClinicalHistoryEvents(childId: String): List<ClinicalHistoryEvent> {
    return if (childId == DEFAULT_CHILD_KAFUXI.id) {
      listOf(
        ClinicalHistoryEvent(
          id = "hist-1-$childId",
          childId = childId,
          type = "ALLERGY",
          title = "Alergia à Penicilina / Amoxicilina",
          date = "2025-05-14",
          facilityOrDoctor = "Hospital Pediátrico David Bernardino",
          severity = "GRAVE",
          notes = "Urticária generalizada após toma oral. Contraindicado uso de beta-lactâmicos sem supervisão.",
          verifiedBy = "Dr. António Gaspar"
        ),
        ClinicalHistoryEvent(
          id = "hist-2-$childId",
          childId = childId,
          type = "HOSPITALIZATION",
          title = "Observação por Bronquiolite Aguda (24h)",
          date = "2025-08-03",
          facilityOrDoctor = "Clínica Sagrada Esperança",
          severity = "MODERADA",
          notes = "Oxigenoterapia de suporte e nebulização salina. Alta clínica completa.",
          verifiedBy = "Dra. Teresa de Carvalho"
        ),
        ClinicalHistoryEvent(
          id = "hist-3-$childId",
          childId = childId,
          type = "INTOLERANCE",
          title = "Sensibilidade ligeira a sumo cítrico concentrado",
          date = "2026-02-11",
          facilityOrDoctor = "Registo Familiar",
          severity = "LEVE",
          notes = "Eritema perioral transitório; oferecer frutas maduras não ácidas.",
          verifiedBy = "Teresa Paulo (Mãe)"
        )
      )
    } else {
      listOf(
        ClinicalHistoryEvent(
          id = "hist-nz-1-$childId",
          childId = childId,
          type = "CHRONIC",
          title = "Vigilância de Prematuridade Ligeira (36 semanas)",
          date = "2026-05-10",
          facilityOrDoctor = "Maternidade Lucrécia Paim",
          severity = "LEVE",
          notes = "Boa recuperação ponderal em seguimento mensal de puericultura.",
          verifiedBy = "Equipa Neonatal"
        )
      )
    }
  }

  val ANGOLA_PROVINCE_CENTROIDS: Map<String, Pair<Double, Double>> = mapOf(
    "Luanda • Rangel" to (-8.8260 to 13.2570),
    "Luanda • Maianga" to (-8.8365 to 13.2350),
    "Luanda • Ingombota" to (-8.8147 to 13.2302),
    "Luanda • Samba / Morro Bento" to (-8.9020 to 13.1950),
    "Luanda • Kilamba / Belas" to (-9.0005 to 13.2680),
    "Luanda • Viana" to (-8.9035 to 13.3740),
    "Benguela" to (-12.5763 to 13.4055),
    "Huambo" to (-12.7761 to 15.7392)
  )

  val HEALTH_DIRECTORY_ANGOLA = listOf(
    HealthDirectoryFacility(
      id = "fac-2",
      name = "Centro de Saúde do Rangel (Posto PAV)",
      category = "VACCINATION_POST",
      establishmentTypeLabel = "Centro de Saúde & Posto PAV",
      description = "Unidade pública de cuidados primários com posto de vacinação PAV e puericultura infantil.",
      province = "Luanda",
      municipality = "Rangel",
      neighborhood = "Nelito Soares",
      provinceCity = "Luanda • Rangel",
      address = "Bairro Nelito Soares, Distrito do Rangel, Luanda",
      latitude = -8.8258,
      longitude = 13.2584,
      phone = "+244 923 441 100",
      altPhone = "+244 222 000 000",
      whatsapp = "+244 923 441 100",
      hours = "Seg–Sex 07:30–16:00 • Sáb 08:00–12:00",
      services = listOf("Vacinação", "Pediatria", "Saúde infantil", "Consulta externa"),
      hasPediatrics = true,
      hasPediatricEmergency = false,
      consultationDaysHours = "Seg, Qua e Sex • 08:00–14:00 (Puericultura e Pediatria Geral)",
      vaccinationDaysHours = "Seg a Sex • 07:30–15:00 | Sábados • 08:00–12:00",
      confirmedVaccines = listOf("BCG", "HEP-B 0", "VOP", "VPI", "PENTA", "PNEUMO", "ROTA", "SARAMPO", "FA", "DTP Reforço", "VIT-A"),
      vaccinationSessions = listOf(
        VaccinationSessionInfo(
          id = "vs-rangel-1",
          vaccineNameOrCode = "DTP Reforço / Pentavalente / Pólio (VOP/VPI)",
          daysLabel = "Seg a Sex",
          hoursLabel = "07:30–14:30",
          campaignNote = "Levar Cartão de Saúde da Criança; sessão regular PAV.",
          requiresStockConfirmation = true
        ),
        VaccinationSessionInfo(
          id = "vs-rangel-2",
          vaccineNameOrCode = "BCG / Sarampo / Febre Amarela (FA)",
          daysLabel = "Terças, Quintas e Sábados",
          hoursLabel = "08:00–12:30",
          campaignNote = "Abertura de frascos multidose no período da manhã.",
          requiresStockConfirmation = true
        )
      ),
      sector = FacilitySector.PUBLIC,
      serviceConditions = "Atendimento público gratuito no âmbito do PAV; confirmar disponibilidade de doses antes da deslocação.",
      lastConfirmedDate = "2026-10-12",
      dataSource = "Directório de Referência Crescer+ (Sujeito a confirmação local)",
      verificationStatus = FacilityVerificationStatus.VERIFIED,
      isIllustrative = false,
      verified = true,
      acceptsInsurance = false
    ),
    HealthDirectoryFacility(
      id = "fac-1",
      name = "Hospital Pediátrico David Bernardino",
      category = "HOSPITAL",
      establishmentTypeLabel = "Hospital Pediátrico de Referência",
      description = "Unidade hospitalar nacional dedicada à pediatria, internamento e urgência pediátrica 24h.",
      province = "Luanda",
      municipality = "Maianga",
      neighborhood = "Maianga",
      provinceCity = "Luanda • Maianga",
      address = "Rua Amílcar Cabral, Maianga, Luanda",
      latitude = -8.8362,
      longitude = 13.2358,
      phone = "+244 222 334 501",
      altPhone = "+244 923 000 112",
      hours = "Urgência Pediátrica 24h • Consultas Seg–Sex 08:00–15:30",
      services = listOf("Urgência pediátrica", "Pediatria", "Consulta externa", "Saúde infantil", "Vacinação"),
      hasPediatrics = true,
      hasPediatricEmergency = true,
      consultationDaysHours = "Seg a Sex • 08:00–15:00 (Especialidades Pediátricas)",
      vaccinationDaysHours = "Seg a Sex • 08:00–12:30 (Vacinação de apoio e seguimento)",
      confirmedVaccines = listOf("BCG", "HEP-B 0", "VOP", "PENTA", "SARAMPO", "FA", "DTP Reforço"),
      vaccinationSessions = listOf(
        VaccinationSessionInfo(
          id = "vs-hpdb-1",
          vaccineNameOrCode = "DTP Reforço / Sarampo / Pentavalente / BCG",
          daysLabel = "Seg a Sex",
          hoursLabel = "08:00–12:30",
          campaignNote = "Prioridade para crianças internadas e seguimento especializado.",
          requiresStockConfirmation = true
        )
      ),
      sector = FacilitySector.PUBLIC,
      serviceConditions = "Serviço público nacional com banco de urgência pediátrica 24h.",
      lastConfirmedDate = "2026-10-14",
      dataSource = "Directório Público Referenciado (Confirmar contactos na unidade)",
      verificationStatus = FacilityVerificationStatus.VERIFIED,
      verified = true,
      acceptsInsurance = true
    ),
    HealthDirectoryFacility(
      id = "fac-maianga-cmi",
      name = "Centro Materno-Infantil da Maianga",
      category = "HEALTH_CENTER",
      establishmentTypeLabel = "Centro Materno-Infantil",
      description = "Acompanhamento de puericultura, saúde materna, nutrição infantil e calendário PAV.",
      province = "Luanda",
      municipality = "Maianga",
      neighborhood = "Cassenda",
      provinceCity = "Luanda • Maianga",
      address = "Bairro Cassenda, Maianga, Luanda",
      latitude = -8.8485,
      longitude = 13.2321,
      phone = "+244 923 512 800",
      whatsapp = "+244 923 512 800",
      hours = "Seg–Sex 07:30–15:30",
      services = listOf("Vacinação", "Saúde infantil", "Pediatria", "Consulta externa"),
      hasPediatrics = true,
      hasPediatricEmergency = false,
      consultationDaysHours = "Terças e Quintas • 08:00–13:30 (Saúde Infantil e Nutrição)",
      vaccinationDaysHours = "Seg a Sex • 08:00–14:00",
      confirmedVaccines = listOf("BCG", "HEP-B 0", "VOP", "VPI", "PENTA", "PNEUMO", "ROTA", "MEN C", "SARAMPO", "FA", "DTP Reforço"),
      vaccinationSessions = listOf(
        VaccinationSessionInfo(
          id = "vs-cmi-1",
          vaccineNameOrCode = "PENTA / PNEUMO / ROTA / VOP / DTP Reforço",
          daysLabel = "Seg a Sex",
          hoursLabel = "08:00–14:00",
          campaignNote = "Trazer caderneta física de vacinação; confirmar estoque diário.",
          requiresStockConfirmation = true
        )
      ),
      sector = FacilitySector.PUBLIC,
      serviceConditions = "Atendimento por ordem de chegada no período da manhã para vacinação.",
      lastConfirmedDate = "2026-10-10",
      dataSource = "Rede de Cuidados Primários de Luanda (Confirmar horários)",
      verificationStatus = FacilityVerificationStatus.VERIFIED,
      verified = true,
      acceptsInsurance = false
    ),
    HealthDirectoryFacility(
      id = "fac-3",
      name = "Clínica Sagrada Esperança — Pediatria",
      category = "CLINIC",
      establishmentTypeLabel = "Clínica Privada (Atendimento Pediátrico)",
      description = "Clínica multidisciplinar com consultas de pediatria geral, urgência infantil e imunização.",
      province = "Luanda",
      municipality = "Ingombota",
      neighborhood = "Ilha do Cabo",
      provinceCity = "Luanda • Ilha do Cabo",
      address = "Av. Murtala Mohamed, Ilha de Luanda",
      latitude = -8.7956,
      longitude = 13.2189,
      phone = "+244 222 309 800",
      altPhone = "+244 923 166 700",
      whatsapp = "+244 923 166 700",
      hours = "Atendimento 24h",
      services = listOf("Pediatria", "Urgência pediátrica", "Consulta externa", "Vacinação", "Saúde infantil"),
      hasPediatrics = true,
      hasPediatricEmergency = true,
      consultationDaysHours = "Seg a Sáb • 08:00–18:00 (Marcação prévia)",
      vaccinationDaysHours = "Seg a Sex • 08:30–16:00 (Mediante marcação e confirmação)",
      confirmedVaccines = listOf("BCG", "PENTA", "PNEUMO", "ROTA", "MEN C", "MEN B", "SARAMPO", "FA", "DTP Reforço"),
      vaccinationSessions = listOf(
        VaccinationSessionInfo(
          id = "vs-cse-1",
          vaccineNameOrCode = "DTP Reforço / MEN B / MEN C / PENTA / SARAMPO",
          daysLabel = "Seg a Sex",
          hoursLabel = "08:30–16:00",
          campaignNote = "Atendimento por marcação telefónica; confirmar disponibilidade de vacinas.",
          requiresStockConfirmation = true
        )
      ),
      sector = FacilitySector.PRIVATE,
      serviceConditions = "Atendimento privado e por seguros/convénios de saúde mediante marcação.",
      lastConfirmedDate = "2026-10-15",
      dataSource = "Directório Crescer+ (Contactos sujeitos a confirmação)",
      verificationStatus = FacilityVerificationStatus.VERIFIED,
      verified = true,
      acceptsInsurance = true
    ),
    HealthDirectoryFacility(
      id = "fac-kilamba-pav",
      name = "Posto de Vacinação & Saúde Infantil do Kilamba",
      category = "VACCINATION_POST",
      establishmentTypeLabel = "Posto de Vacinação Comunitário",
      description = "Posto dedicado à cobertura vacinal infantil, vitamina A e acompanhamento ponderal na Centralidade do Kilamba.",
      province = "Luanda",
      municipality = "Belas",
      neighborhood = "Kilamba",
      provinceCity = "Luanda • Kilamba",
      address = "Quarteirão K, Centralidade do Kilamba, Belas, Luanda",
      latitude = -9.0012,
      longitude = 13.2689,
      phone = "+244 924 710 420",
      whatsapp = "+244 924 710 420",
      hours = "Seg–Sex 08:00–15:00",
      services = listOf("Vacinação", "Saúde infantil"),
      hasPediatrics = true,
      hasPediatricEmergency = false,
      consultationDaysHours = "Seg e Qua • 08:30–13:00 (Vigilância de crescimento)",
      vaccinationDaysHours = "Seg a Sex • 08:00–14:30",
      confirmedVaccines = listOf("VOP", "VPI", "PENTA", "PNEUMO", "ROTA", "SARAMPO", "FA", "DTP Reforço", "VIT-A"),
      vaccinationSessions = listOf(
        VaccinationSessionInfo(
          id = "vs-kilamba-1",
          vaccineNameOrCode = "DTP Reforço / VOP / PENTA / SARAMPO / VIT-A",
          daysLabel = "Seg a Sex",
          hoursLabel = "08:00–14:30",
          campaignNote = "Acesso directo para crianças residentes em Belas e Kilamba.",
          requiresStockConfirmation = true
        )
      ),
      sector = FacilitySector.PUBLIC,
      serviceConditions = "Serviço público gratuito; leve documento de identificação e Cartão de Saúde.",
      lastConfirmedDate = "2026-10-11",
      dataSource = "Directório Crescer+ (Confirmar antes da ida)",
      verificationStatus = FacilityVerificationStatus.VERIFIED,
      verified = true,
      acceptsInsurance = false
    ),
    HealthDirectoryFacility(
      id = "fac-4",
      name = "Dra. Teresa de Carvalho (Pediatra)",
      category = "PEDIATRICIAN",
      establishmentTypeLabel = "Consultório Pediátrico",
      description = "Consultas programadas de puericultura, acompanhamento de desenvolvimento infantil e nutrição.",
      province = "Luanda",
      municipality = "Ingombota",
      neighborhood = "Kinaxixi",
      provinceCity = "Luanda • Ingombota",
      address = "Consultório Pediátrico Central, Largo do Kinaxixi, Luanda",
      latitude = -8.8174,
      longitude = 13.2375,
      phone = "+244 923 887 766",
      whatsapp = "+244 923 887 766",
      hours = "Ter & Qui 08:30–14:00",
      services = listOf("Pediatria", "Consulta externa", "Saúde infantil"),
      hasPediatrics = true,
      hasPediatricEmergency = false,
      consultationDaysHours = "Terças e Quintas • 08:30–14:00",
      vaccinationDaysHours = "",
      sector = FacilitySector.PRIVATE,
      serviceConditions = "Consultas por marcação prévia.",
      lastConfirmedDate = "2026-10-08",
      dataSource = "Agenda Clínica Privada",
      verificationStatus = FacilityVerificationStatus.VERIFIED,
      verified = true,
      acceptsInsurance = true
    ),
    HealthDirectoryFacility(
      id = "fac-5",
      name = "Laboratório de Análises Clínicas Multiperfil",
      category = "LAB",
      establishmentTypeLabel = "Laboratório & Diagnóstico Pediátrico",
      description = "Colheitas pediátricas, análises hematológicas, despiste de malária e exames bioquímicos.",
      province = "Luanda",
      municipality = "Samba",
      neighborhood = "Morro Bento",
      provinceCity = "Luanda • Morro Bento",
      address = "Rua da Samba, Morro Bento, Luanda",
      latitude = -8.9025,
      longitude = 13.1955,
      phone = "+244 226 430 200",
      hours = "Seg–Sáb 06:30–18:00",
      services = listOf("Consulta externa", "Pediatria", "Urgência pediátrica"),
      hasPediatrics = true,
      hasPediatricEmergency = true,
      consultationDaysHours = "Seg a Sáb • 06:30–18:00 (Colheita Pediátrica)",
      vaccinationDaysHours = "",
      sector = FacilitySector.PRIVATE,
      serviceConditions = "Aceita seguros de saúde e atendimento privado; urgência clínica 24h na unidade hospitalar.",
      lastConfirmedDate = "2026-10-09",
      dataSource = "Directório Crescer+ (Sujeito a confirmação)",
      verificationStatus = FacilityVerificationStatus.VERIFIED,
      verified = true,
      acceptsInsurance = true
    ),
    HealthDirectoryFacility(
      id = "fac-6",
      name = "Farmácia Central de Luanda (24h)",
      category = "PHARMACY",
      establishmentTypeLabel = "Farmácia Pediátrica 24h",
      description = "Dispensação de medicação pediátrica prescrita, sais de reidratação oral e termómetros.",
      province = "Luanda",
      municipality = "Ingombota",
      neighborhood = "Baixa",
      provinceCity = "Luanda • Ingombota",
      address = "Largo da Independência, Luanda",
      latitude = -8.8211,
      longitude = 13.2349,
      phone = "+244 924 110 220",
      hours = "Aberto 24 horas",
      services = listOf("Saúde infantil"),
      hasPediatrics = false,
      hasPediatricEmergency = false,
      consultationDaysHours = "Atendimento farmacêutico contínuo 24h",
      vaccinationDaysHours = "",
      sector = FacilitySector.PRIVATE,
      serviceConditions = "Venda mediante apresentação de receita médica quando exigida.",
      lastConfirmedDate = "2026-10-01",
      dataSource = "Directório Crescer+ (Confirmar disponibilidade)",
      verificationStatus = FacilityVerificationStatus.VERIFIED,
      verified = true,
      acceptsInsurance = true
    ),
    HealthDirectoryFacility(
      id = "fac-viana-cs",
      name = "Centro de Saúde de Referência de Viana",
      category = "HEALTH_CENTER",
      establishmentTypeLabel = "Centro de Saúde (Dados a Actualizar)",
      description = "Centro de saúde com atendimento materno-infantil e posto de vacinação no município de Viana.",
      province = "Luanda",
      municipality = "Viana",
      neighborhood = "Viana Sede",
      provinceCity = "Luanda • Viana",
      address = "Estrada de Catete, Viana Sede, Luanda",
      latitude = -8.9038,
      longitude = 13.3745,
      phone = "+244 923 000 410",
      hours = "Seg–Sex 08:00–15:00 (Sujeito a confirmação)",
      services = listOf("Vacinação", "Saúde infantil", "Consulta externa"),
      hasPediatrics = true,
      hasPediatricEmergency = false,
      consultationDaysHours = "Seg a Sex • Manhã (Confirmar escala)",
      vaccinationDaysHours = "Seg, Qua e Sex • 08:00–13:00 (Confirmar antes da ida)",
      confirmedVaccines = listOf("BCG", "PENTA", "SARAMPO", "DTP Reforço"),
      vaccinationSessions = listOf(
        VaccinationSessionInfo(
          id = "vs-viana-1",
          vaccineNameOrCode = "Vacinação PAV de rotina",
          daysLabel = "Seg, Qua e Sex",
          hoursLabel = "08:00–13:00",
          campaignNote = "Registo antigo: ligue antes para confirmar doses e horários actualizados.",
          requiresStockConfirmation = true
        )
      ),
      sector = FacilitySector.PUBLIC,
      serviceConditions = "Informação registada há mais de 90 dias — confirmação telefónica indispensável.",
      lastConfirmedDate = "2026-06-15",
      dataSource = "Registo Comunitário (Aguardando revalidação)",
      verificationStatus = FacilityVerificationStatus.OUTDATED,
      verificationNote = "Última confirmação há mais de 90 dias. Telefone e estoque de vacinas podem ter sofrido alterações.",
      verified = false,
      acceptsInsurance = false
    ),
    HealthDirectoryFacility(
      id = "fac-7",
      name = "Hospital Geral de Benguela — Ala Infantil",
      category = "HOSPITAL",
      establishmentTypeLabel = "Hospital Provincial (Pediatria)",
      description = "Hospital de referência em Benguela com urgência pediátrica e consultas infantis.",
      province = "Benguela",
      municipality = "Benguela",
      neighborhood = "Centro",
      provinceCity = "Benguela",
      address = "Rua 10 de Fevereiro, Benguela",
      latitude = -12.5763,
      longitude = 13.4055,
      phone = "+244 272 232 410",
      hours = "Urgência 24h",
      services = listOf("Urgência pediátrica", "Pediatria", "Consulta externa", "Vacinação"),
      hasPediatrics = true,
      hasPediatricEmergency = true,
      consultationDaysHours = "Seg a Sex • 08:00–15:00",
      vaccinationDaysHours = "Seg a Sex • 08:00–13:00",
      confirmedVaccines = listOf("BCG", "PENTA", "VOP", "SARAMPO", "FA", "DTP Reforço"),
      sector = FacilitySector.PUBLIC,
      serviceConditions = "Atendimento público provincial 24h para urgências pediátricas.",
      lastConfirmedDate = "2026-10-05",
      dataSource = "Directório Provincial Crescer+",
      verificationStatus = FacilityVerificationStatus.VERIFIED,
      verified = true,
      acceptsInsurance = false
    ),
    HealthDirectoryFacility(
      id = "fac-8",
      name = "Hospital Central do Huambo — Pediatria",
      category = "HOSPITAL",
      establishmentTypeLabel = "Hospital Central (Pediatria)",
      description = "Atendimento pediátrico, urgência infantil e acompanhamento especializado no Planalto Central.",
      province = "Huambo",
      municipality = "Huambo",
      neighborhood = "Cidade Alta",
      provinceCity = "Huambo",
      address = "Av. Norton de Matos, Huambo",
      latitude = -12.7761,
      longitude = 15.7392,
      phone = "+244 241 220 315",
      hours = "Urgência 24h",
      services = listOf("Urgência pediátrica", "Pediatria", "Saúde infantil", "Vacinação"),
      hasPediatrics = true,
      hasPediatricEmergency = true,
      consultationDaysHours = "Seg a Sex • 08:00–15:00",
      vaccinationDaysHours = "Seg, Qua e Sex • 08:00–12:30",
      confirmedVaccines = listOf("BCG", "PENTA", "VOP", "SARAMPO", "FA", "DTP Reforço"),
      sector = FacilitySector.PUBLIC,
      serviceConditions = "Atendimento público; confirmar disponibilidade específica para vacinas de reforço.",
      lastConfirmedDate = "2026-10-04",
      dataSource = "Directório Provincial Crescer+",
      verificationStatus = FacilityVerificationStatus.VERIFIED,
      verified = true,
      acceptsInsurance = false
    ),
    HealthDirectoryFacility(
      id = "fac-exemplo-modelo",
      name = "Clínica Pediátrica de Exemplo (Modelo de Ficha)",
      category = "CLINIC",
      establishmentTypeLabel = "Clínica Pediátrica (Ficha Modelo)",
      description = "Modelo ilustrativo de ficha de unidade com dados sujeitos a validação institucional.",
      province = "Luanda",
      municipality = "Talatona",
      neighborhood = "Talatona",
      provinceCity = "Luanda • Talatona",
      address = "Via S10, Talatona, Luanda (Exemplo ilustrativo)",
      latitude = -8.9205,
      longitude = 13.1852,
      phone = "+244 900 000 000",
      whatsapp = "+244 900 000 000",
      hours = "Seg–Sáb 08:00–18:00",
      services = listOf("Pediatria", "Consulta externa", "Saúde infantil", "Vacinação"),
      hasPediatrics = true,
      hasPediatricEmergency = false,
      consultationDaysHours = "Seg a Sex • 08:30–17:00 | Sáb • 08:30–13:00",
      vaccinationDaysHours = "Terças e Quintas • 08:30–12:30 (Sujeito a confirmação)",
      confirmedVaccines = listOf("PENTA", "SARAMPO"),
      sector = FacilitySector.CONVENTIONED,
      serviceConditions = "Ficha ilustrativa para demonstração de estrutura informativa; contactos pendentes de validação.",
      lastConfirmedDate = "2026-10-15",
      dataSource = "Modelo Ilustrativo Crescer+ Saúde",
      verificationStatus = FacilityVerificationStatus.PENDING_VALIDATION,
      isIllustrative = true,
      verificationNote = "Unidade de exemplo para demonstrar o modelo de ficha e o fluxo de validação editorial.",
      verified = false,
      acceptsInsurance = true
    )
  )

  val COMMERCIAL_PLANS = listOf(
    SubscriptionPlanTier(
      id = "plan-familia",
      tierCode = "FAMILIA",
      name = "Crescer+ Família",
      audience = "Pais e Encarregados de Educação",
      priceLabel = "Gratuito • Base Essencial",
      badge = "Activo",
      features = listOf(
        "Até 3 crianças registadas no Cartão de Saúde PAV",
        "Armazenamento offline Room + sincronização Firestore",
        "Cartão de vacina físico digital e ficha SOS de emergência",
        "Linha temporal básica e alertas preventivos"
      )
    ),
    SubscriptionPlanTier(
      id = "plan-premium",
      tierCode = "PREMIUM",
      name = "Crescer+ Premium",
      audience = "Famílias com Acompanhamento Integral",
      priceLabel = "3.500 Kz / mês",
      badge = "Recomendado",
      features = listOf(
        "Crianças ilimitadas (0–18 anos) e exportação PDF completa",
        "Crescer+ Assistente IA para preparação de consultas",
        "Arquivo ilimitado de exames, receitas e fotos clínicas",
        "Partilha familiar multi-tutores com controlo de consentimentos"
      )
    ),
    SubscriptionPlanTier(
      id = "plan-profissional",
      tierCode = "PROFISSIONAL",
      name = "Crescer+ Profissional",
      audience = "Pediatras, Enfermeiros e Clínicas",
      priceLabel = "14.900 Kz / mês (Institucional)",
      badge = "B2B Clínico",
      features = listOf(
        "Portal Clínico verificado (Médico Pediatra & Enfermeiro)",
        "Registo rápido de consultas, vacinas PAV com lote/fabricante",
        "Histórico auditável de acessos e selo de unidade verificada",
        "Destaque prioritário no Directório de Saúde Angola"
      )
    )
  )
}
