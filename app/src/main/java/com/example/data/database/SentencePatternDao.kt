package com.example.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SentencePatternDao {
    @Query("SELECT * FROM sentence_patterns ORDER BY id ASC")
    fun getAllSentencePatterns(): Flow<List<SentencePatternEntity>>

    @Query("SELECT * FROM sentence_patterns")
    suspend fun getAllSentencePatternsDirect(): List<SentencePatternEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSentencePattern(pattern: SentencePatternEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(patterns: List<SentencePatternEntity>)

    @Update
    suspend fun updateSentencePattern(pattern: SentencePatternEntity)

    @Delete
    suspend fun deleteSentencePattern(pattern: SentencePatternEntity)

    @Query("DELETE FROM sentence_patterns WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("DELETE FROM sentence_patterns")
    suspend fun clearAll()
}
