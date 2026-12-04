package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.GrowthRecord
import java.util.UUID

@Entity(
  tableName = "clinical_growth_records",
  indices = [Index(value = ["childId"]), Index(value = ["date"])]
)
data class GrowthRecordEntity(
  @PrimaryKey val id: String = UUID.randomUUID().toString(),
  val childId: String,
  val date: String,
  val ageMonths: Int,
  val weightKg: Double,
  val heightCm: Double,
  val headCircumferenceCm: Double,
  val nutritionalStatus: String = "EUTROPHIC",
  val notes: String = "",
  val createdAt: Long = System.currentTimeMillis()
)

fun GrowthRecordEntity.toDomainGrowth(): GrowthRecord {
  return GrowthRecord(
    id = id,
    childId = childId,
    date = date,
    ageMonths = ageMonths,
    weightKg = weightKg,
    heightCm = heightCm,
    headCircumferenceCm = headCircumferenceCm,
    nutritionalStatus = nutritionalStatus,
    notes = notes
  )
}

fun GrowthRecord.toGrowthEntity(): GrowthRecordEntity {
  return GrowthRecordEntity(
    id = id,
    childId = childId,
    date = date,
    ageMonths = ageMonths,
    weightKg = weightKg,
    heightCm = heightCm,
    headCircumferenceCm = headCircumferenceCm,
    nutritionalStatus = nutritionalStatus,
    notes = notes
  )
}
