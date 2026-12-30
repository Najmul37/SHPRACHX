package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass

@Entity(tableName = "prepositions")
@JsonClass(generateAdapter = true)
data class PrepositionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val preposition: String,
    val cefrLevel: String, // A1, A2, B1, B2, C1
    val requiredCase: String, // "Akkusativ", "Dativ", "Akkusativ + Dativ"
    val englishMeaning: String,
    val banglaMeaning: String,
    val usageRule: String,
    val exampleSentence: String,
    val isLearned: Boolean = false,
    val lastReviewed: Long = 0L,
    val isImported: Boolean = false,
    val isDeleted: Boolean = false,
    val validationError: String = ""
)
