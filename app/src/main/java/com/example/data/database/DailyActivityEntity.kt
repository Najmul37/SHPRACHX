package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass

@Entity(tableName = "daily_activity")
@JsonClass(generateAdapter = true)
data class DailyActivityEntity(
    @PrimaryKey val date: String, // "yyyy-MM-dd"
    val wordsLearned: Int = 0,
    val reviewsCompleted: Int = 0,
    val masteredCards: Int = 0,
    val practiceSessions: Int = 0
)
