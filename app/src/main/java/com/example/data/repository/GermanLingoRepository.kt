package com.example.data.repository

import com.example.data.database.UserStatsDao
import com.example.data.database.UserStatsEntity
import com.example.data.database.VocabularyDao
import com.example.data.database.VocabularyEntity
import com.example.data.database.DailyActivityDao
import com.example.data.database.DailyActivityEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

import com.example.data.database.ConnectorDao
import com.example.data.database.ConnectorEntity
import com.example.data.database.PrepositionDao
import com.example.data.database.PrepositionEntity
import com.example.data.database.SentencePatternDao
import com.example.data.database.SentencePatternEntity
import com.example.data.database.FolderDao
import com.example.data.database.FolderEntity
import com.example.data.database.NoteDao
import com.example.data.database.NoteEntity
import androidx.room.withTransaction
import com.example.data.database.AppDatabase
import com.example.data.database.ThemaDao
import com.example.data.database.ThemaEntity
import com.example.data.database.VocabThemaLinkDao
import com.example.data.database.VocabThemaLinkEntity
import kotlinx.coroutines.flow.emptyFlow

class GermanLingoRepository(
    private val vocabularyDao: VocabularyDao,
    private val userStatsDao: UserStatsDao,
    private val connectorDao: ConnectorDao,
    private val prepositionDao: PrepositionDao,
    private val sentencePatternDao: SentencePatternDao,
    private val dailyActivityDao: DailyActivityDao,
    private val folderDao: FolderDao,
    private val noteDao: NoteDao,
    private val themaDao: ThemaDao? = null,
    private val vocabThemaLinkDao: VocabThemaLinkDao? = null,
    private val database: AppDatabase? = null
) {
    private suspend fun <T> runInTransaction(block: suspend () -> T): T {
        val db = database
        return if (db != null) db.withTransaction { block() } else block()
    }
    val allVocabulary: Flow<List<VocabularyEntity>> = vocabularyDao.getAllVocabularyFlow()

    val allConnectors: Flow<List<ConnectorEntity>> = connectorDao.getAllConnectors()

    val allPrepositions: Flow<List<PrepositionEntity>> = prepositionDao.getAllPrepositions()

    val allSentencePatterns: Flow<List<SentencePatternEntity>> = sentencePatternDao.getAllSentencePatterns()

    val allDailyActivity: Flow<List<DailyActivityEntity>> = dailyActivityDao.getAllActivitiesFlow()

    val allFolders: Flow<List<FolderEntity>> = folderDao.getAllFoldersFlow()

    val allNotes: Flow<List<NoteEntity>> = noteDao.getAllNotesFlow()

    val allThemas: Flow<List<ThemaEntity>> = themaDao?.getAllThemasFlow() ?: emptyFlow()

    val allVocabThemaLinks: Flow<List<VocabThemaLinkEntity>> =
        vocabThemaLinkDao?.getAllLinksFlow() ?: emptyFlow()

    suspend fun getThemasDirect(): List<ThemaEntity> = themaDao?.getAllThemasDirect() ?: emptyList()

    suspend fun getVocabThemaLinksDirect(): List<VocabThemaLinkEntity> =
        vocabThemaLinkDao?.getAllLinksDirect() ?: emptyList()

    suspend fun getLinksForVocab(vocabId: Int): List<VocabThemaLinkEntity> =
        vocabThemaLinkDao?.getLinksForVocab(vocabId) ?: emptyList()

    suspend fun insertVocabThemaLink(link: VocabThemaLinkEntity) {
        vocabThemaLinkDao?.insertLink(link)
    }

    suspend fun insertVocabThemaLinks(links: List<VocabThemaLinkEntity>) {
        if (links.isNotEmpty()) {
            vocabThemaLinkDao?.insertLinks(links)
        }
    }

    suspend fun deleteVocabThemaLink(vocabId: Int, themaId: String) {
        vocabThemaLinkDao?.deleteLink(vocabId, themaId)
    }

    suspend fun deleteLinksForVocab(vocabId: Int) {
        vocabThemaLinkDao?.deleteLinksForVocab(vocabId)
    }

    suspend fun deleteLinksForThema(themaId: String) {
        vocabThemaLinkDao?.deleteLinksForThema(themaId)
    }

    suspend fun clearAllVocabThemaLinks() {
        vocabThemaLinkDao?.clearAllLinks()
    }

    suspend fun getMaxThemaNumberForLevel(level: String): Int =
        themaDao?.getMaxThemaNumberForLevel(level) ?: 0

    /**
     * Deterministically renumbers all active (non-deleted) Themen belonging strictly to [level]
     * so display numbers are always consecutive starting at 1 (01, 02, 03, ...).
     * Never changes themaId, cefrLevel, themaName, createdAt, or vocabulary relationships.
     */
    suspend fun renumberActiveThemasForLevel(level: String): List<ThemaEntity> {
        val dao = themaDao ?: return emptyList()
        val cleanLevel = level.trim().uppercase()
        if (cleanLevel.isEmpty()) return emptyList()

        return runInTransaction {
            renumberActiveThemasForLevelInTx(dao, cleanLevel)
        }
    }

    private suspend fun renumberActiveThemasForLevelInTx(
        dao: ThemaDao,
        cleanLevel: String
    ): List<ThemaEntity> {
        val activeThemas = dao.getActiveThemasForLevel(cleanLevel)
        val result = ArrayList<ThemaEntity>(activeThemas.size)
        activeThemas.forEachIndexed { index, thema ->
            val expectedNumber = index + 1
            if (thema.themaNumber != expectedNumber) {
                dao.updateThemaNumber(thema.themaId, expectedNumber)
                vocabThemaLinkDao?.updateThemaNumberForLinks(thema.themaId, expectedNumber)
                vocabularyDao.updateThemaNumber(thema.themaId, expectedNumber)
                result.add(thema.copy(themaNumber = expectedNumber))
            } else {
                result.add(thema)
            }
        }
        return result
    }

    /**
     * Atomically compacts any existing gaps in [level], assigns the next consecutive display number,
     * and inserts a new Thema with a stable UUID themaId.
     */
    suspend fun createThemaWithNextNumber(
        level: String,
        themaName: String,
        createdAt: Long = System.currentTimeMillis()
    ): ThemaEntity {
        val dao = themaDao
        val cleanLevel = level.trim().uppercase().ifEmpty { "A1" }
        val cleanName = themaName.trim().ifEmpty { "General Mix" }

        return runInTransaction {
            val active = if (dao != null) renumberActiveThemasForLevelInTx(dao, cleanLevel) else emptyList()
            val nextNum = active.size + 1
            val created = ThemaEntity(
                themaId = java.util.UUID.randomUUID().toString(),
                cefrLevel = cleanLevel,
                themaNumber = nextNum,
                themaName = cleanName,
                createdAt = createdAt
            )
            dao?.insertThema(created)
            created
        }
    }

    suspend fun getThemaById(themaId: String): ThemaEntity? =
        themaDao?.getThemaById(themaId)

    suspend fun getActiveThemaByLevelAndName(level: String, name: String): ThemaEntity? =
        themaDao?.getActiveThemaByLevelAndName(level, name)

    suspend fun insertThema(thema: ThemaEntity) {
        themaDao?.insertThema(thema)
    }

    suspend fun insertThemas(themas: List<ThemaEntity>) {
        if (themas.isNotEmpty()) {
            themaDao?.insertThemas(themas)
        }
    }

    suspend fun deleteThemaSafely(themaId: String) {
        runInTransaction {
            val dao = themaDao
            val targetThema = dao?.getThemaById(themaId)
            val linkedEntries = vocabThemaLinkDao?.getLinksForThema(themaId) ?: emptyList()

            vocabThemaLinkDao?.deleteLinksForThema(themaId)
            vocabularyDao.clearThemaMetadata(themaId)
            dao?.softDeleteThema(themaId)

            // If any linked word still belongs to another active Thema, promote its remaining primary link metadata
            for (entry in linkedEntries) {
                val remaining = vocabThemaLinkDao?.getLinksForVocab(entry.vocabId)?.firstOrNull()
                if (remaining != null) {
                    val vocab = vocabularyDao.getVocabularyById(entry.vocabId)
                    if (vocab != null && !vocab.isDeleted && vocab.themaId.isBlank()) {
                        vocabularyDao.updateWord(
                            vocab.copy(
                                themaId = remaining.themaId,
                                themaName = remaining.themaName,
                                themaNumber = remaining.themaNumber
                            )
                        )
                    }
                }
            }

            // Renumber ONLY the CEFR level containing the deleted Thema, keeping themaIds & vocab links intact
            val affectedLevel = targetThema?.cefrLevel?.trim()?.uppercase()
            if (dao != null && !affectedLevel.isNullOrEmpty()) {
                renumberActiveThemasForLevelInTx(dao, affectedLevel)
            }
        }
    }

    suspend fun renameThemaSafely(themaId: String, newName: String) {
        runInTransaction {
            themaDao?.updateThemaName(themaId, newName)
            vocabThemaLinkDao?.updateThemaNameForLinks(themaId, newName)
            vocabularyDao.updateThemaName(themaId, newName)
        }
    }

    suspend fun clearAllThemas() {
        vocabThemaLinkDao?.clearAllLinks()
        themaDao?.clearAllThemas()
    }

    fun getNotesInFolderFlow(folderId: String): Flow<List<NoteEntity>> = noteDao.getNotesInFolderFlow(folderId)

    suspend fun getFoldersDirect(): List<FolderEntity> = folderDao.getAllFoldersDirect()

    suspend fun getNotesDirect(): List<NoteEntity> = noteDao.getAllNotesDirect()

    suspend fun insertFolder(folder: FolderEntity) = folderDao.insertFolder(folder)

    suspend fun insertFolders(folders: List<FolderEntity>) = folderDao.insertFolders(folders)

    suspend fun deleteFolderById(id: String) = folderDao.deleteFolderById(id)

    suspend fun clearAllFolders() = folderDao.clearAllFolders()

    suspend fun insertNote(note: NoteEntity) = noteDao.insertNote(note)

    suspend fun insertNotes(notes: List<NoteEntity>) = noteDao.insertNotes(notes)

    suspend fun getNoteById(id: String): NoteEntity? = noteDao.getNoteById(id)

    suspend fun deleteNoteById(id: String) = noteDao.deleteNoteById(id)

    suspend fun clearAllNotes() = noteDao.clearAllNotes()

    suspend fun getDailyActivity(date: String): DailyActivityEntity =
        dailyActivityDao.getActivityByDate(date) ?: DailyActivityEntity(date = date)

    suspend fun saveDailyActivity(activity: DailyActivityEntity) =
        dailyActivityDao.insertActivity(activity)

    suspend fun clearDailyActivity() =
        dailyActivityDao.clearAll()

    suspend fun insertSentencePattern(pattern: SentencePatternEntity) =
        sentencePatternDao.insertSentencePattern(pattern)

    suspend fun insertSentencePatterns(patterns: List<SentencePatternEntity>) =
        sentencePatternDao.insertAll(patterns)

    suspend fun updateSentencePattern(pattern: SentencePatternEntity) =
        sentencePatternDao.updateSentencePattern(pattern)

    suspend fun deleteSentencePattern(pattern: SentencePatternEntity) =
        sentencePatternDao.deleteSentencePattern(pattern)

    suspend fun deleteSentencePatternById(id: Int) =
        sentencePatternDao.deleteById(id)

    suspend fun clearAllSentencePatterns() =
        sentencePatternDao.clearAll()

    suspend fun insertPreposition(preposition: PrepositionEntity) =
        prepositionDao.insertPreposition(preposition)

    suspend fun insertPrepositions(prepositions: List<PrepositionEntity>) =
        prepositionDao.insertAll(prepositions)

    suspend fun updatePreposition(preposition: PrepositionEntity) =
        prepositionDao.updatePreposition(preposition)

    suspend fun deletePreposition(preposition: PrepositionEntity) =
        prepositionDao.deletePreposition(preposition)

    suspend fun deletePrepositionById(id: Int) =
        prepositionDao.deleteById(id)

    suspend fun clearAllPrepositions() =
        prepositionDao.clearAll()

    suspend fun insertConnector(connector: ConnectorEntity) =
        connectorDao.insertConnector(connector)

    suspend fun insertConnectors(connectors: List<ConnectorEntity>) =
        connectorDao.insertAll(connectors)

    suspend fun updateConnector(connector: ConnectorEntity) =
        connectorDao.updateConnector(connector)

    suspend fun deleteConnector(connector: ConnectorEntity) =
        connectorDao.deleteConnector(connector)

    suspend fun deleteConnectorById(id: Int) =
        connectorDao.deleteById(id)

    suspend fun clearAllConnectors() =
        connectorDao.clearAll()

    fun getVocabularyByLevel(level: String): Flow<List<VocabularyEntity>> = 
        if (level == "ALL") vocabularyDao.getAllVocabularyFlow() 
        else vocabularyDao.getVocabularyByLevelFlow(level)

    fun getReviewVocabularyFlow(currentTimestamp: Long): Flow<List<VocabularyEntity>> =
        vocabularyDao.getReviewVocabulary(currentTimestamp)

    val userStatsFlow: Flow<UserStatsEntity> = userStatsDao.getUserStatsFlow().map { it ?: UserStatsEntity() }

    suspend fun insertVocabulary(vocabList: List<VocabularyEntity>) = 
        vocabularyDao.insertVocabulary(vocabList)

    suspend fun insertVocabularyReturningIds(vocabList: List<VocabularyEntity>): List<Long> =
        vocabularyDao.insertVocabularyReturningIds(vocabList)

    suspend fun updateVocabularyWord(vocab: VocabularyEntity) = 
        vocabularyDao.updateWord(vocab)

    suspend fun getVocabularyById(id: Int): VocabularyEntity? =
        vocabularyDao.getVocabularyById(id)

    suspend fun deleteVocabularyWord(vocab: VocabularyEntity) = 
        vocabularyDao.deleteWord(vocab)

    suspend fun getVocabCount(): Int = vocabularyDao.getCount()

    suspend fun getUnlearnedVocabulary(level: String): List<VocabularyEntity> =
        if (level == "ALL") vocabularyDao.getAllUnlearnedVocabulary()
        else vocabularyDao.getUnlearnedVocabularyByLevel(level)

    suspend fun getUserStats(): UserStatsEntity = 
        userStatsDao.getUserStatsDirect() ?: UserStatsEntity()

    suspend fun hasUserStats(): Boolean =
        userStatsDao.getUserStatsDirect() != null

    suspend fun saveUserStats(stats: UserStatsEntity) = 
        userStatsDao.insertStats(stats)

    suspend fun clearAllVocabulary() =
        vocabularyDao.clearAll()

    suspend fun getVocabularyDirect(): List<VocabularyEntity> =
        vocabularyDao.getAllVocabularyDirect()

    suspend fun getConnectorsDirect(): List<ConnectorEntity> =
        connectorDao.getAllConnectorsDirect()

    suspend fun getPrepositionsDirect(): List<PrepositionEntity> =
        prepositionDao.getAllPrepositionsDirect()

    suspend fun getSentencePatternsDirect(): List<SentencePatternEntity> =
        sentencePatternDao.getAllSentencePatternsDirect()

    suspend fun getDailyActivitiesDirect(): List<DailyActivityEntity> =
        dailyActivityDao.getAllActivitiesDirect()

    suspend fun resetAllProgress() {
        vocabularyDao.resetAllProgress()
        userStatsDao.insertStats(UserStatsEntity())
        dailyActivityDao.clearAll()
    }
}
