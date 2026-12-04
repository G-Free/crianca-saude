package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ClinicalExamDao {
  @Query("SELECT * FROM clinical_exams WHERE childId = :childId ORDER BY date DESC, createdAt DESC")
  fun getExamsForChildFlow(childId: String): Flow<List<ClinicalExamEntity>>

  @Query("SELECT * FROM clinical_exams ORDER BY date DESC, createdAt DESC")
  fun getAllExamsFlow(): Flow<List<ClinicalExamEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertExam(exam: ClinicalExamEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertExams(exams: List<ClinicalExamEntity>)

  @Query("DELETE FROM clinical_exams WHERE childId = :childId")
  suspend fun deleteExamsForChild(childId: String)

  @Query("SELECT COUNT(*) FROM clinical_exams")
  suspend fun getTotalCount(): Int
}
