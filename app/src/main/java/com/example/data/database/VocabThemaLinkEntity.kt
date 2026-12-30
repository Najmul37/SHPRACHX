package com.example.data.database

import androidx.room.Entity
import androidx.room.Index
import com.squareup.moshi.JsonClass

/**
 * Junction table supporting zero-duplication many-to-many associations between
 * a single [VocabularyEntity] (`vocabId`) and one or more [ThemaEntity] groups (`themaId`).
 */
@Entity(
    tableName = "vocab_thema_links",
    primaryKeys = ["vocabId", "themaId"],
    indices = [
        Index(value = ["vocabId"]),
        Index(value = ["themaId"]),
        Index(value = ["cefrLevel", "themaId"])
    ]
)
@JsonClass(generateAdapter = true)
data class VocabThemaLinkEntity(
    val vocabId: Int,
    val themaId: String,
    val cefrLevel: String,
    val themaNumber: Int,
    val themaName: String,
    val createdAt: Long = System.currentTimeMillis()
)
