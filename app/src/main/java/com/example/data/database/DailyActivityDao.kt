package com.example.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyActivityDao {
    @Query("SELECT * FROM daily_activity ORDER BY date ASC")
    fun getAllActivitiesFlow(): Flow<List<DailyActivityEntity>>

    @Query("SELECT * FROM daily_activity")
    suspend fun getAllActivitiesDirect(): List<DailyActivityEntity>

    @Query("SELECT * FROM daily_activity WHERE date = :date LIMIT 1")
    suspend fun getActivityByDate(date: String): DailyActivityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivity(activity: DailyActivityEntity)

    @Query("DELETE FROM daily_activity")
    suspend fun clearAll()
}
