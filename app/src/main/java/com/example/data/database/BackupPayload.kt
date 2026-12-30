package com.example.data.database

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class BackupPayload(
    val version: Int = 1,
    val timestamp: Long = System.currentTimeMillis(),
    val vocabularies: List<VocabularyEntity>,
    val userStats: UserStatsEntity,
    val connectors: List<ConnectorEntity>,
    val prepositions: List<PrepositionEntity>,
    val sentencePatterns: List<SentencePatternEntity>,
    val dailyActivities: List<DailyActivityEntity>,
    val folders: List<FolderEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val practiceNounSession: String? = null,
    val practiceVerbSession: String? = null,
    val practiceAdjectiveSession: String? = null,
    val practiceOthersSession: String? = null,
    val profileUsername: String? = null,
    val profileMemberSince: String? = null,
    val themas: List<ThemaEntity> = emptyList(),
    val vocabThemaLinks: List<VocabThemaLinkEntity> = emptyList()
)
