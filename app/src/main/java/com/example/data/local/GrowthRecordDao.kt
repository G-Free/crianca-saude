package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GrowthRecordDao {
  @Query("SELECT * FROM clinical_growth_records WHERE childId = :childId ORDER BY ageMonths ASC, date ASC")
  fun getGrowthRecordsForChildFlow(childId: String): Flow<List<GrowthRecordEntity>>

  @Query("SELECT * FROM clinical_growth_records ORDER BY ageMonths ASC, date ASC")
  fun getAllGrowthRecordsFlow(): Flow<List<GrowthRecordEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertGrowthRecord(record: GrowthRecordEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertGrowthRecords(records: List<GrowthRecordEntity>)

  @Query("DELETE FROM clinical_growth_records WHERE childId = :childId")
  suspend fun deleteGrowthForChild(childId: String)

  @Query("SELECT COUNT(*) FROM clinical_growth_records")
  suspend fun getTotalCount(): Int
}
