package com.example.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface VocabularyDao {
    @Query("SELECT * FROM vocabulary")
    fun getAllVocabularyFlow(): Flow<List<VocabularyEntity>>

    @Query("SELECT * FROM vocabulary")
    suspend fun getAllVocabularyDirect(): List<VocabularyEntity>

    @Query("SELECT * FROM vocabulary WHERE id = :id")
    suspend fun getVocabularyById(id: Int): VocabularyEntity?

    @Query("SELECT * FROM vocabulary WHERE cefrLevel = :level")
    fun getVocabularyByLevelFlow(level: String): Flow<List<VocabularyEntity>>

    @Query("SELECT * FROM vocabulary WHERE cefrLevel = :level AND isLearned = 0 AND isArchived = 0")
    fun getUnlearnedVocabularyByLevel(level: String): List<VocabularyEntity>

    @Query("SELECT * FROM vocabulary WHERE isLearned = 0 AND isArchived = 0")
    fun getAllUnlearnedVocabulary(): List<VocabularyEntity>

    @Query("SELECT * FROM vocabulary WHERE isLearned = 1 AND isArchived = 0 AND nextReviewTimestamp <= :currentTimestamp")
    fun getReviewVocabulary(currentTimestamp: Long): Flow<List<VocabularyEntity>>

    @Query("SELECT COUNT(*) FROM vocabulary")
    suspend fun getCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVocabulary(vocabList: List<VocabularyEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVocabularyReturningIds(vocabList: List<VocabularyEntity>): List<Long>

    @Update
    suspend fun updateWord(vocab: VocabularyEntity)

    @Delete
    suspend fun deleteWord(vocab: VocabularyEntity)

    @Query("UPDATE vocabulary SET isLearned = 0, nextReviewTimestamp = 0, difficultyRating = '', isConfused = 0, easyStreak = 0, isArchived = 0")
    suspend fun resetAllProgress()

    @Query("UPDATE vocabulary SET themaName = :newName WHERE themaId = :themaId")
    suspend fun updateThemaName(themaId: String, newName: String)

    @Query("UPDATE vocabulary SET themaNumber = :newNumber WHERE themaId = :themaId")
    suspend fun updateThemaNumber(themaId: String, newNumber: Int)

    @Query("UPDATE vocabulary SET themaId = '', themaName = '', themaNumber = 0 WHERE themaId = :themaId")
    suspend fun clearThemaMetadata(themaId: String)

    @Query("DELETE FROM vocabulary")
    suspend fun clearAll()
}
