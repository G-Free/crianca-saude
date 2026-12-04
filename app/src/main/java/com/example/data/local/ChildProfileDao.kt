package com.example.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ChildProfileDao {
  @Query("SELECT * FROM child_profiles ORDER BY createdAt ASC")
  fun getAllProfilesFlow(): Flow<List<ChildProfileEntity>>

  @Query("SELECT * FROM child_profiles WHERE id = :id LIMIT 1")
  suspend fun getProfileById(id: String): ChildProfileEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertProfile(profile: ChildProfileEntity)

  @Update
  suspend fun updateProfile(profile: ChildProfileEntity)

  @Delete
  suspend fun deleteProfile(profile: ChildProfileEntity)

  @Query("DELETE FROM child_profiles WHERE id = :id")
  suspend fun deleteProfileById(id: String)

  @Query("SELECT COUNT(*) FROM child_profiles")
  suspend fun getCount(): Int
}
