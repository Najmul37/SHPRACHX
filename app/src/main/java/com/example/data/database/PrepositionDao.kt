package com.example.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface PrepositionDao {
    @Query("SELECT * FROM prepositions ORDER BY id ASC")
    fun getAllPrepositions(): Flow<List<PrepositionEntity>>

    @Query("SELECT * FROM prepositions")
    suspend fun getAllPrepositionsDirect(): List<PrepositionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreposition(preposition: PrepositionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(prepositions: List<PrepositionEntity>)

    @Update
    suspend fun updatePreposition(preposition: PrepositionEntity)

    @Delete
    suspend fun deletePreposition(preposition: PrepositionEntity)

    @Query("DELETE FROM prepositions WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("DELETE FROM prepositions")
    suspend fun clearAll()
}
