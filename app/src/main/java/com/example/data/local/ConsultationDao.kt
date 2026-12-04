package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ConsultationDao {
  @Query("SELECT * FROM clinical_consultations WHERE childId = :childId ORDER BY date DESC, createdAt DESC")
  fun getConsultationsForChildFlow(childId: String): Flow<List<ConsultationEntity>>

  @Query("SELECT * FROM clinical_consultations ORDER BY date DESC, createdAt DESC")
  fun getAllConsultationsFlow(): Flow<List<ConsultationEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertConsultation(consultation: ConsultationEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertConsultations(consultations: List<ConsultationEntity>)

  @Query("DELETE FROM clinical_consultations WHERE id = :id")
  suspend fun deleteConsultation(id: String)

  @Query("DELETE FROM clinical_consultations WHERE childId = :childId")
  suspend fun deleteConsultationsForChild(childId: String)

  @Query("SELECT COUNT(*) FROM clinical_consultations")
  suspend fun getTotalCount(): Int
}
