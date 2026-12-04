package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.Consultation
import java.util.UUID

@Entity(
  tableName = "clinical_consultations",
  indices = [Index(value = ["childId"]), Index(value = ["date"])]
)
data class ConsultationEntity(
  @PrimaryKey val id: String = UUID.randomUUID().toString(),
  val childId: String,
  val date: String, // YYYY-MM-DD
  val healthFacility: String = "Clínica General Katondo",
  val doctorName: String = "Dra. Teresa de Carvalho",
  val specialty: String = "Pediatria Geral",
  val reason: String = "Consulta de Rotina e Puericultura",
  val diagnosis: String = "Desenvolvimento adequado e boa evolução ponderal",
  val treatmentPlan: String = "Manter aleitamento e vacinação em dia",
  val returnDate: String = "",
  val notes: String = "",
  val weightKg: Double = 0.0,
  val heightCm: Double = 0.0,
  val temperatureC: Double = 0.0,
  val createdAt: Long = System.currentTimeMillis()
)

fun ConsultationEntity.toDomainConsultation(): Consultation {
  return Consultation(
    id = id,
    childId = childId,
    date = date,
    healthFacility = healthFacility,
    doctorName = doctorName,
    specialty = specialty,
    reason = reason,
    diagnosis = diagnosis,
    treatmentPlan = treatmentPlan,
    returnDate = returnDate,
    notes = if (weightKg > 0 || heightCm > 0 || temperatureC > 0) {
      val vitals = "Sinais vitais: ${if (weightKg > 0) "$weightKg kg" else ""}${if (heightCm > 0) " • $heightCm cm" else ""}${if (temperatureC > 0) " • $temperatureC ºC" else ""}".trim()
      if (notes.isBlank()) vitals else "$notes\n$vitals"
    } else notes
  )
}

fun Consultation.toConsultationEntity(): ConsultationEntity {
  return ConsultationEntity(
    id = id,
    childId = childId,
    date = date,
    healthFacility = healthFacility,
    doctorName = doctorName,
    specialty = specialty,
    reason = reason,
    diagnosis = diagnosis,
    treatmentPlan = treatmentPlan,
    returnDate = returnDate,
    notes = notes
  )
}
