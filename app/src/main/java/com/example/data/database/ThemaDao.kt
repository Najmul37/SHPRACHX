package com.example.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ThemaDao {
    @Query("SELECT * FROM themas WHERE isDeleted = 0 ORDER BY cefrLevel ASC, themaNumber ASC, createdAt ASC")
    fun getAllThemasFlow(): Flow<List<ThemaEntity>>

    @Query("SELECT * FROM themas ORDER BY cefrLevel ASC, themaNumber ASC, createdAt ASC")
    suspend fun getAllThemasDirect(): List<ThemaEntity>

    @Query("SELECT MAX(themaNumber) FROM themas WHERE UPPER(cefrLevel) = UPPER(:level)")
    suspend fun getMaxThemaNumberForLevel(level: String): Int?

    @Query("SELECT * FROM themas WHERE themaId = :themaId LIMIT 1")
    suspend fun getThemaById(themaId: String): ThemaEntity?

    @Query(
        "SELECT * FROM themas WHERE isDeleted = 0 AND UPPER(cefrLevel) = UPPER(:level) " +
            "AND LOWER(TRIM(themaName)) = LOWER(TRIM(:name)) LIMIT 1"
    )
    suspend fun getActiveThemaByLevelAndName(level: String, name: String): ThemaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertThema(thema: ThemaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertThemas(themas: List<ThemaEntity>)

    @Query("UPDATE themas SET isDeleted = 1 WHERE themaId = :themaId")
    suspend fun softDeleteThema(themaId: String)

    @Query("DELETE FROM themas")
    suspend fun clearAllThemas()
}
