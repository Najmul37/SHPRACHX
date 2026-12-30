package com.example.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VocabThemaLinkDao {
    @Query("SELECT * FROM vocab_thema_links ORDER BY cefrLevel ASC, themaNumber ASC, createdAt ASC")
    fun getAllLinksFlow(): Flow<List<VocabThemaLinkEntity>>

    @Query("SELECT * FROM vocab_thema_links ORDER BY cefrLevel ASC, themaNumber ASC, createdAt ASC")
    suspend fun getAllLinksDirect(): List<VocabThemaLinkEntity>

    @Query("SELECT * FROM vocab_thema_links WHERE vocabId = :vocabId ORDER BY cefrLevel ASC, themaNumber ASC")
    suspend fun getLinksForVocab(vocabId: Int): List<VocabThemaLinkEntity>

    @Query("SELECT * FROM vocab_thema_links WHERE themaId = :themaId")
    suspend fun getLinksForThema(themaId: String): List<VocabThemaLinkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLink(link: VocabThemaLinkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLinks(links: List<VocabThemaLinkEntity>)

    @Query("DELETE FROM vocab_thema_links WHERE vocabId = :vocabId AND themaId = :themaId")
    suspend fun deleteLink(vocabId: Int, themaId: String)

    @Query("DELETE FROM vocab_thema_links WHERE vocabId = :vocabId")
    suspend fun deleteLinksForVocab(vocabId: Int)

    @Query("UPDATE vocab_thema_links SET themaName = :newName WHERE themaId = :themaId")
    suspend fun updateThemaNameForLinks(themaId: String, newName: String)

    @Query("UPDATE vocab_thema_links SET themaNumber = :newNumber WHERE themaId = :themaId")
    suspend fun updateThemaNumberForLinks(themaId: String, newNumber: Int)

    @Query("DELETE FROM vocab_thema_links WHERE themaId = :themaId")
    suspend fun deleteLinksForThema(themaId: String)

    @Query("DELETE FROM vocab_thema_links")
    suspend fun clearAllLinks()
}
