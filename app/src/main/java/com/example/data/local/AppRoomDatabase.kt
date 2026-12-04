package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [
    ChildProfileEntity::class,
    VaccineEntity::class,
    ClinicalDiaryEntity::class,
    ConsultationEntity::class,
    GrowthRecordEntity::class,
    ClinicalExamEntity::class
  ],
  version = 5,
  exportSchema = false
)
abstract class AppRoomDatabase : RoomDatabase() {
  abstract fun childProfileDao(): ChildProfileDao
  abstract fun vaccineDao(): VaccineDao
  abstract fun clinicalDiaryDao(): ClinicalDiaryDao
  abstract fun consultationDao(): ConsultationDao
  abstract fun growthRecordDao(): GrowthRecordDao
  abstract fun clinicalExamDao(): ClinicalExamDao

  companion object {
    @Volatile
    private var INSTANCE: AppRoomDatabase? = null

    fun getDatabase(context: Context): AppRoomDatabase {
      return INSTANCE ?: synchronized(this) {
        val instance = Room.databaseBuilder(
          context.applicationContext,
          AppRoomDatabase::class.java,
          "crianca_saude_room.db"
        )
          .fallbackToDestructiveMigration()
          .build()
        INSTANCE = instance
        instance
      }
    }
  }
}
