package ao.gfree.criancasaude.data.remote

// FICHEIRO GERADO a partir de domain/Models.kt (ver scripts/gen_dtos.py). Não editar à mão.

import ao.gfree.criancasaude.domain.*
import dev.gitlive.firebase.firestore.BaseTimestamp
import dev.gitlive.firebase.firestore.Timestamp
import kotlinx.serialization.Serializable

@Serializable
data class ChildDto(
  val id: String = "",
  val userId: String = "",
  val fullName: String = "",
  val birthDate: String = "",
  val gender: String = "",
  val bloodType: String = "",
  val allergies: String = "",
  val chronicConditions: String = "",
  val emergencyContactName: String = "",
  val emergencyContactPhone: String = "",
  val secondaryContactName: String = "",
  val secondaryContactPhone: String = "",
  val healthCenter: String = "",
  val photoUri: String = "",
  val updatedAt: BaseTimestamp? = Timestamp.ServerTimestamp,
)

fun Child.toDto(uid: String) = ChildDto(
    id = id,
    userId = uid,
    fullName = fullName,
    birthDate = birthDate,
    gender = gender,
    bloodType = bloodType,
    allergies = allergies,
    chronicConditions = chronicConditions,
    emergencyContactName = emergencyContactName,
    emergencyContactPhone = emergencyContactPhone,
    secondaryContactName = secondaryContactName,
    secondaryContactPhone = secondaryContactPhone,
    healthCenter = healthCenter,
    photoUri = photoUri,
)

fun ChildDto.toDomain(updatedAtMillis: Long) = Child(
    id = id,
    userId = userId,
    fullName = fullName,
    birthDate = birthDate,
    gender = gender,
    bloodType = bloodType,
    allergies = allergies,
    chronicConditions = chronicConditions,
    emergencyContactName = emergencyContactName,
    emergencyContactPhone = emergencyContactPhone,
    secondaryContactName = secondaryContactName,
    secondaryContactPhone = secondaryContactPhone,
    healthCenter = healthCenter,
    photoUri = photoUri,
    updatedAt = updatedAtMillis,
)

@Serializable
data class VaccineRecordDto(
  val id: String = "",
  val userId: String = "",
  val childId: String = "",
  val vaccineCode: String = "",
  val vaccineName: String = "",
  val doseLabel: String = "",
  val targetAgeMonths: Int = 0,
  val status: String = "",
  val scheduledDate: String = "",
  val administeredDate: String = "",
  val batchNumber: String = "",
  val manufacturer: String = "",
  val healthPost: String = "",
  val vaccinatorName: String = "",
  val notes: String = "",
  val updatedAt: BaseTimestamp? = Timestamp.ServerTimestamp,
)

fun VaccineRecord.toDto(uid: String) = VaccineRecordDto(
    id = id,
    userId = uid,
    childId = childId,
    vaccineCode = vaccineCode,
    vaccineName = vaccineName,
    doseLabel = doseLabel,
    targetAgeMonths = targetAgeMonths,
    status = status,
    scheduledDate = scheduledDate,
    administeredDate = administeredDate,
    batchNumber = batchNumber,
    manufacturer = manufacturer,
    healthPost = healthPost,
    vaccinatorName = vaccinatorName,
    notes = notes,
)

fun VaccineRecordDto.toDomain(updatedAtMillis: Long) = VaccineRecord(
    id = id,
    userId = userId,
    childId = childId,
    vaccineCode = vaccineCode,
    vaccineName = vaccineName,
    doseLabel = doseLabel,
    targetAgeMonths = targetAgeMonths,
    status = status,
    scheduledDate = scheduledDate,
    administeredDate = administeredDate,
    batchNumber = batchNumber,
    manufacturer = manufacturer,
    healthPost = healthPost,
    vaccinatorName = vaccinatorName,
    notes = notes,
    updatedAt = updatedAtMillis,
)

@Serializable
data class GrowthRecordDto(
  val id: String = "",
  val userId: String = "",
  val childId: String = "",
  val date: String = "",
  val ageMonths: Int = 0,
  val weightKg: Double = 0.0,
  val heightCm: Double = 0.0,
  val headCircumferenceCm: Double = 0.0,
  val nutritionalStatus: String = "",
  val notes: String = "",
  val updatedAt: BaseTimestamp? = Timestamp.ServerTimestamp,
)

fun GrowthRecord.toDto(uid: String) = GrowthRecordDto(
    id = id,
    userId = uid,
    childId = childId,
    date = date,
    ageMonths = ageMonths,
    weightKg = weightKg,
    heightCm = heightCm,
    headCircumferenceCm = headCircumferenceCm,
    nutritionalStatus = nutritionalStatus,
    notes = notes,
)

fun GrowthRecordDto.toDomain(updatedAtMillis: Long) = GrowthRecord(
    id = id,
    userId = userId,
    childId = childId,
    date = date,
    ageMonths = ageMonths,
    weightKg = weightKg,
    heightCm = heightCm,
    headCircumferenceCm = headCircumferenceCm,
    nutritionalStatus = nutritionalStatus,
    notes = notes,
    updatedAt = updatedAtMillis,
)

@Serializable
data class MedicationDto(
  val id: String = "",
  val userId: String = "",
  val childId: String = "",
  val name: String = "",
  val dosage: String = "",
  val frequencyHours: Int = 0,
  val startDate: String = "",
  val durationDays: Int = 0,
  val instructions: String = "",
  val active: Boolean = false,
  val nextDoseTime: String = "",
  val dosesTakenToday: Int = 0,
  val totalDosesToday: Int = 0,
  val lastTakenTimestamp: String = "",
  val updatedAt: BaseTimestamp? = Timestamp.ServerTimestamp,
)

fun Medication.toDto(uid: String) = MedicationDto(
    id = id,
    userId = uid,
    childId = childId,
    name = name,
    dosage = dosage,
    frequencyHours = frequencyHours,
    startDate = startDate,
    durationDays = durationDays,
    instructions = instructions,
    active = active,
    nextDoseTime = nextDoseTime,
    dosesTakenToday = dosesTakenToday,
    totalDosesToday = totalDosesToday,
    lastTakenTimestamp = lastTakenTimestamp,
)

fun MedicationDto.toDomain(updatedAtMillis: Long) = Medication(
    id = id,
    userId = userId,
    childId = childId,
    name = name,
    dosage = dosage,
    frequencyHours = frequencyHours,
    startDate = startDate,
    durationDays = durationDays,
    instructions = instructions,
    active = active,
    nextDoseTime = nextDoseTime,
    dosesTakenToday = dosesTakenToday,
    totalDosesToday = totalDosesToday,
    lastTakenTimestamp = lastTakenTimestamp,
    updatedAt = updatedAtMillis,
)

@Serializable
data class ConsultationDto(
  val id: String = "",
  val userId: String = "",
  val childId: String = "",
  val date: String = "",
  val healthFacility: String = "",
  val doctorName: String = "",
  val specialty: String = "",
  val reason: String = "",
  val diagnosis: String = "",
  val treatmentPlan: String = "",
  val returnDate: String = "",
  val notes: String = "",
  val updatedAt: BaseTimestamp? = Timestamp.ServerTimestamp,
)

fun Consultation.toDto(uid: String) = ConsultationDto(
    id = id,
    userId = uid,
    childId = childId,
    date = date,
    healthFacility = healthFacility,
    doctorName = doctorName,
    specialty = specialty,
    reason = reason,
    diagnosis = diagnosis,
    treatmentPlan = treatmentPlan,
    returnDate = returnDate,
    notes = notes,
)

fun ConsultationDto.toDomain(updatedAtMillis: Long) = Consultation(
    id = id,
    userId = userId,
    childId = childId,
    date = date,
    healthFacility = healthFacility,
    doctorName = doctorName,
    specialty = specialty,
    reason = reason,
    diagnosis = diagnosis,
    treatmentPlan = treatmentPlan,
    returnDate = returnDate,
    notes = notes,
    updatedAt = updatedAtMillis,
)

@Serializable
data class ClinicalExamDto(
  val id: String = "",
  val userId: String = "",
  val childId: String = "",
  val title: String = "",
  val category: String = "",
  val date: String = "",
  val facility: String = "",
  val resultSummary: String = "",
  val isAbnormal: Boolean = false,
  val notes: String = "",
  val updatedAt: BaseTimestamp? = Timestamp.ServerTimestamp,
)

fun ClinicalExam.toDto(uid: String) = ClinicalExamDto(
    id = id,
    userId = uid,
    childId = childId,
    title = title,
    category = category,
    date = date,
    facility = facility,
    resultSummary = resultSummary,
    isAbnormal = isAbnormal,
    notes = notes,
)

fun ClinicalExamDto.toDomain(updatedAtMillis: Long) = ClinicalExam(
    id = id,
    userId = userId,
    childId = childId,
    title = title,
    category = category,
    date = date,
    facility = facility,
    resultSummary = resultSummary,
    isAbnormal = isAbnormal,
    notes = notes,
    updatedAt = updatedAtMillis,
)

@Serializable
data class ClinicalDiaryEntryDto(
  val id: String = "",
  val userId: String = "",
  val childId: String = "",
  val vaccineId: String = "",
  val vaccineName: String = "",
  val date: String = "",
  val time: String = "",
  val temperature: Double = 0.0,
  val symptoms: List<String> = emptyList(),
  val severity: String = "",
  val actionTaken: String = "",
  val notes: String = "",
  val createdAt: Long = 0L,
  val updatedAt: BaseTimestamp? = Timestamp.ServerTimestamp,
)

fun ClinicalDiaryEntry.toDto(uid: String) = ClinicalDiaryEntryDto(
    id = id,
    userId = uid,
    childId = childId,
    vaccineId = vaccineId,
    vaccineName = vaccineName,
    date = date,
    time = time,
    temperature = temperature,
    symptoms = symptoms,
    severity = severity,
    actionTaken = actionTaken,
    notes = notes,
    createdAt = createdAt,
)

fun ClinicalDiaryEntryDto.toDomain(updatedAtMillis: Long) = ClinicalDiaryEntry(
    id = id,
    childId = childId,
    vaccineId = vaccineId,
    vaccineName = vaccineName,
    date = date,
    time = time,
    temperature = temperature,
    symptoms = symptoms,
    severity = severity,
    actionTaken = actionTaken,
    notes = notes,
    createdAt = createdAt,
)

@Serializable
data class HealthGoalDto(
  val id: String = "",
  val userId: String = "",
  val childId: String = "",
  val hydrationTargetMl: Int = 0,
  val hydrationCurrentMl: Int = 0,
  val hydrationIntervalHours: Int = 0,
  val activityTargetMinutes: Int = 0,
  val activityCurrentMinutes: Int = 0,
  val streakDays: Int = 0,
  val lastUpdatedDate: String = "",
  val updatedAt: BaseTimestamp? = Timestamp.ServerTimestamp,
)

fun HealthGoal.toDto(uid: String) = HealthGoalDto(
    id = id,
    userId = uid,
    childId = childId,
    hydrationTargetMl = hydrationTargetMl,
    hydrationCurrentMl = hydrationCurrentMl,
    hydrationIntervalHours = hydrationIntervalHours,
    activityTargetMinutes = activityTargetMinutes,
    activityCurrentMinutes = activityCurrentMinutes,
    streakDays = streakDays,
    lastUpdatedDate = lastUpdatedDate,
)

fun HealthGoalDto.toDomain(updatedAtMillis: Long) = HealthGoal(
    id = id,
    userId = userId,
    childId = childId,
    hydrationTargetMl = hydrationTargetMl,
    hydrationCurrentMl = hydrationCurrentMl,
    hydrationIntervalHours = hydrationIntervalHours,
    activityTargetMinutes = activityTargetMinutes,
    activityCurrentMinutes = activityCurrentMinutes,
    streakDays = streakDays,
    lastUpdatedDate = lastUpdatedDate,
    updatedAt = updatedAtMillis,
)

@Serializable
data class DoctorContactDto(
  val id: String = "",
  val userId: String = "",
  val name: String = "",
  val specialty: String = "",
  val phoneNumber: String = "",
  val email: String = "",
  val facility: String = "",
  val notes: String = "",
  val updatedAt: BaseTimestamp? = Timestamp.ServerTimestamp,
)

fun DoctorContact.toDto(uid: String) = DoctorContactDto(
    id = id,
    userId = uid,
    name = name,
    specialty = specialty,
    phoneNumber = phoneNumber,
    email = email,
    facility = facility,
    notes = notes,
)

fun DoctorContactDto.toDomain(updatedAtMillis: Long) = DoctorContact(
    id = id,
    userId = userId,
    name = name,
    specialty = specialty,
    phoneNumber = phoneNumber,
    email = email,
    facility = facility,
    notes = notes,
    updatedAt = updatedAtMillis,
)

@Serializable
data class DevelopmentalMilestoneDto(
  val id: String = "",
  val userId: String = "",
  val childId: String = "",
  val domain: String = "",
  val title: String = "",
  val targetAgeMonths: Int = 0,
  val achieved: Boolean = false,
  val achievedDate: String = "",
  val observerName: String = "",
  val observerRole: String = "",
  val notes: String = "",
  val updatedAt: BaseTimestamp? = Timestamp.ServerTimestamp,
)

fun DevelopmentalMilestone.toDto(uid: String) = DevelopmentalMilestoneDto(
    id = id,
    userId = uid,
    childId = childId,
    domain = domain,
    title = title,
    targetAgeMonths = targetAgeMonths,
    achieved = achieved,
    achievedDate = achievedDate,
    observerName = observerName,
    observerRole = observerRole,
    notes = notes,
)

fun DevelopmentalMilestoneDto.toDomain(updatedAtMillis: Long) = DevelopmentalMilestone(
    id = id,
    childId = childId,
    domain = domain,
    title = title,
    targetAgeMonths = targetAgeMonths,
    achieved = achieved,
    achievedDate = achievedDate,
    observerName = observerName,
    observerRole = observerRole,
    notes = notes,
)

@Serializable
data class BabyRoutineEntryDto(
  val id: String = "",
  val userId: String = "",
  val childId: String = "",
  val category: String = "",
  val title: String = "",
  val detail: String = "",
  val date: String = "",
  val time: String = "",
  val reactionNotes: String = "",
  val authorName: String = "",
  val updatedAt: BaseTimestamp? = Timestamp.ServerTimestamp,
)

fun BabyRoutineEntry.toDto(uid: String) = BabyRoutineEntryDto(
    id = id,
    userId = uid,
    childId = childId,
    category = category,
    title = title,
    detail = detail,
    date = date,
    time = time,
    reactionNotes = reactionNotes,
    authorName = authorName,
)

fun BabyRoutineEntryDto.toDomain(updatedAtMillis: Long) = BabyRoutineEntry(
    id = id,
    childId = childId,
    category = category,
    title = title,
    detail = detail,
    date = date,
    time = time,
    reactionNotes = reactionNotes,
    authorName = authorName,
)

@Serializable
data class ClinicalHistoryEventDto(
  val id: String = "",
  val userId: String = "",
  val childId: String = "",
  val type: String = "",
  val title: String = "",
  val date: String = "",
  val facilityOrDoctor: String = "",
  val severity: String = "",
  val notes: String = "",
  val verifiedBy: String = "",
  val updatedAt: BaseTimestamp? = Timestamp.ServerTimestamp,
)

fun ClinicalHistoryEvent.toDto(uid: String) = ClinicalHistoryEventDto(
    id = id,
    userId = uid,
    childId = childId,
    type = type,
    title = title,
    date = date,
    facilityOrDoctor = facilityOrDoctor,
    severity = severity,
    notes = notes,
    verifiedBy = verifiedBy,
)

fun ClinicalHistoryEventDto.toDomain(updatedAtMillis: Long) = ClinicalHistoryEvent(
    id = id,
    childId = childId,
    type = type,
    title = title,
    date = date,
    facilityOrDoctor = facilityOrDoctor,
    severity = severity,
    notes = notes,
    verifiedBy = verifiedBy,
)

@Serializable
data class ConsentSettingDto(
  val id: String = "",
  val userId: String = "",
  val title: String = "",
  val description: String = "",
  val granted: Boolean = false,
  val updatedAtLabel: String = "",
  val updatedAt: BaseTimestamp? = Timestamp.ServerTimestamp,
)

fun ConsentSetting.toDto(uid: String) = ConsentSettingDto(
    id = id,
    userId = uid,
    title = title,
    description = description,
    granted = granted,
    updatedAtLabel = updatedAtLabel,
)

fun ConsentSettingDto.toDomain(updatedAtMillis: Long) = ConsentSetting(
    id = id,
    title = title,
    description = description,
    granted = granted,
    updatedAtLabel = updatedAtLabel,
)
