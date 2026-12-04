package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.ClinicalDiaryEntry
import java.util.UUID

@Entity(
  tableName = "clinical_diary_entries",
  indices = [Index(value = ["childId"]), Index(value = ["date"])]
)
data class ClinicalDiaryEntity(
  @PrimaryKey val id: String = UUID.randomUUID().toString(),
  val childId: String,
  val vaccineId: String = "",
  val vaccineName: String = "",
  val date: String = "", // YYYY-MM-DD
  val time: String = "", // HH:mm
  val temperature: Double = 0.0,
  val symptomsString: String = "", // Delimited by "|"
  val severity: String = "LEVE", // LEVE, MODERADA, GRAVE
  val actionTaken: String = "",
  val notes: String = "",
  val createdAt: Long = System.currentTimeMillis()
)

fun ClinicalDiaryEntity.toDomainEntry(): ClinicalDiaryEntry {
  val symptomList = if (symptomsString.isBlank()) {
    emptyList()
  } else {
    symptomsString.split("|").filter { it.isNotBlank() }
  }
  return ClinicalDiaryEntry(
    id = id,
    childId = childId,
    vaccineId = vaccineId,
    vaccineName = vaccineName,
    date = date,
    time = time,
    temperature = temperature,
    symptoms = symptomList,
    severity = severity,
    actionTaken = actionTaken,
    notes = notes,
    createdAt = createdAt
  )
}

fun ClinicalDiaryEntry.toDiaryEntity(): ClinicalDiaryEntity {
  return ClinicalDiaryEntity(
    id = id,
    childId = childId,
    vaccineId = vaccineId,
    vaccineName = vaccineName,
    date = date,
    time = time,
    temperature = temperature,
    symptomsString = symptoms.joinToString("|"),
    severity = severity,
    actionTaken = actionTaken,
    notes = notes,
    createdAt = createdAt
  )
}
