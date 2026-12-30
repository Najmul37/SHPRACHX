package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass

@Entity(tableName = "sentence_patterns")
@JsonClass(generateAdapter = true)
data class SentencePatternEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val pattern: String,
    val cefrLevel: String, // A1, A2, B1, B2, C1
    val englishMeaning: String,
    val banglaMeaning: String,
    val structureRule: String,
    val exampleSentence: String,
    val clauseType: String = "", // e.g. Nebensatz, Hauptsatz, Infinitivsatz (AI readiness)
    val grammarPattern: String = "", // e.g. verb end, position 1, position 2 (AI readiness)
    val aiAnalysis: String = "", // e.g. rich analysis string (AI readiness)
    val isLearned: Boolean = false,
    val lastReviewed: Long = 0L,
    val isImported: Boolean = false,
    val isDeleted: Boolean = false,
    val validationError: String = ""
)
