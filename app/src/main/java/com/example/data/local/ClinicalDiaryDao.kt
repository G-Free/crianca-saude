package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ClinicalDiaryDao {
  @Query("SELECT * FROM clinical_diary_entries WHERE childId = :childId ORDER BY date DESC, time DESC, createdAt DESC")
  fun getDiaryFlow(childId: String): Flow<List<ClinicalDiaryEntity>>

  @Query("SELECT * FROM clinical_diary_entries ORDER BY date DESC, createdAt DESC")
  fun getAllDiaryFlow(): Flow<List<ClinicalDiaryEntity>>

  @Query("SELECT * FROM clinical_diary_entries WHERE childId = :childId ORDER BY date DESC, time DESC")
  suspend fun getDiaryEntriesForChild(childId: String): List<ClinicalDiaryEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertEntry(entry: ClinicalDiaryEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertEntries(entries: List<ClinicalDiaryEntity>)

  @Query("DELETE FROM clinical_diary_entries WHERE id = :id")
  suspend fun deleteEntry(id: String)

  @Query("DELETE FROM clinical_diary_entries WHERE childId = :childId")
  suspend fun deleteEntriesForChild(childId: String)

  @Query("SELECT COUNT(*) FROM clinical_diary_entries WHERE childId = :childId")
  suspend fun getCountForChild(childId: String): Int

  @Query("SELECT COUNT(*) FROM clinical_diary_entries")
  suspend fun getTotalCount(): Int
}
