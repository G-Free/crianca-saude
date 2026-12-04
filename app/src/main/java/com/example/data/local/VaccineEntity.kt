package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.VaccineRecord
import java.util.UUID

@Entity(
  tableName = "child_vaccines",
  indices = [Index(value = ["childId"]), Index(value = ["status"])]
)
data class VaccineEntity(
  @PrimaryKey val id: String = UUID.randomUUID().toString(),
  val childId: String,
  val vaccineCode: String,
  val vaccineName: String,
  val doseLabel: String,
  val targetAgeMonths: Int,
  val status: String = "UPCOMING", // COMPLETED, UPCOMING, OVERDUE
  val scheduledDate: String = "", // YYYY-MM-DD
  val administeredDate: String = "", // YYYY-MM-DD
  val batchNumber: String = "",
  val manufacturer: String = "",
  val healthPost: String = "Centro de Saúde do Rangel",
  val vaccinatorName: String = "",
  val notes: String = "",
  val createdAt: Long = System.currentTimeMillis()
)

fun VaccineEntity.toDomainVaccine(): VaccineRecord {
  return VaccineRecord(
    id = id,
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
    notes = notes
  )
}

fun VaccineRecord.toVaccineEntity(): VaccineEntity {
  return VaccineEntity(
    id = id,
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
    notes = notes
  )
}
