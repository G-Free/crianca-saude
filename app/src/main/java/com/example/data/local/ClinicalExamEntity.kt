package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.ClinicalExam
import java.util.UUID

@Entity(
  tableName = "clinical_exams",
  indices = [Index(value = ["childId"]), Index(value = ["date"])]
)
data class ClinicalExamEntity(
  @PrimaryKey val id: String = UUID.randomUUID().toString(),
  val childId: String,
  val title: String,
  val category: String = "LABORATORY",
  val date: String,
  val facility: String,
  val resultSummary: String,
  val isAbnormal: Boolean = false,
  val notes: String = "",
  val createdAt: Long = System.currentTimeMillis()
)

fun ClinicalExamEntity.toDomainExam(): ClinicalExam {
  return ClinicalExam(
    id = id,
    childId = childId,
    title = title,
    category = category,
    date = date,
    facility = facility,
    resultSummary = resultSummary,
    isAbnormal = isAbnormal,
    notes = notes
  )
}

fun ClinicalExam.toExamEntity(): ClinicalExamEntity {
  return ClinicalExamEntity(
    id = id,
    childId = childId,
    title = title,
    category = category,
    date = date,
    facility = facility,
    resultSummary = resultSummary,
    isAbnormal = isAbnormal,
    notes = notes
  )
}
