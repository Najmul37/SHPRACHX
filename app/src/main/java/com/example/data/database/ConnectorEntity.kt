package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass

@Entity(tableName = "connectors")
@JsonClass(generateAdapter = true)
data class ConnectorEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val connector: String,
    val cefrLevel: String, // A1, A2, B1, B2, C1
    val englishMeaning: String,
    val banglaMeaning: String,
    val connectorType: String, // Hauptsatz, Nebensatz, Konjunktion, Adverb
    val grammarRule: String,
    val exampleSentence: String,
    val isLearned: Boolean = false,
    val lastReviewed: Long = 0L,
    val isImported: Boolean = false,
    val isDeleted: Boolean = false,
    val validationError: String = ""
)
