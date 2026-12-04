package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VaccineDao {
  @Query("SELECT * FROM child_vaccines WHERE childId = :childId ORDER BY targetAgeMonths ASC, scheduledDate ASC")
  fun getVaccinesForChildFlow(childId: String): Flow<List<VaccineEntity>>

  @Query("SELECT * FROM child_vaccines ORDER BY targetAgeMonths ASC")
  fun getAllVaccinesFlow(): Flow<List<VaccineEntity>>

  @Query("SELECT * FROM child_vaccines WHERE childId = :childId AND status != 'COMPLETED' ORDER BY scheduledDate ASC, targetAgeMonths ASC")
  fun getUpcomingVaccinesFlow(childId: String): Flow<List<VaccineEntity>>

  @Query("SELECT * FROM child_vaccines WHERE childId = :childId AND status = 'COMPLETED' ORDER BY administeredDate DESC")
  fun getAdministeredVaccinesFlow(childId: String): Flow<List<VaccineEntity>>

  @Query("SELECT * FROM child_vaccines WHERE id = :id LIMIT 1")
  suspend fun getVaccineById(id: String): VaccineEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertVaccines(vaccines: List<VaccineEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertVaccine(vaccine: VaccineEntity)

  @Update
  suspend fun updateVaccine(vaccine: VaccineEntity)

  @Query("UPDATE child_vaccines SET status = 'COMPLETED', administeredDate = :administeredDate, batchNumber = :batch, healthPost = :post, vaccinatorName = :vaccinator WHERE id = :vaccineId")
  suspend fun markAsAdministered(vaccineId: String, administeredDate: String, batch: String, post: String, vaccinator: String)

  @Query("UPDATE child_vaccines SET status = :status, administeredDate = :administeredDate, batchNumber = :batch, manufacturer = :manufacturer, healthPost = :post, vaccinatorName = :vaccinator WHERE id = :vaccineId")
  suspend fun updateVaccineStatus(vaccineId: String, status: String, administeredDate: String, batch: String, manufacturer: String, post: String, vaccinator: String)

  @Delete
  suspend fun deleteVaccine(vaccine: VaccineEntity)

  @Query("DELETE FROM child_vaccines WHERE childId = :childId")
  suspend fun deleteVaccinesForChild(childId: String)

  @Query("SELECT COUNT(*) FROM child_vaccines WHERE childId = :childId")
  suspend fun getVaccinesCountForChild(childId: String): Int

  @Query("SELECT COUNT(*) FROM child_vaccines")
  suspend fun getTotalCount(): Int
}
