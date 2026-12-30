package com.example.data.database
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass

@Entity(tableName = "user_stats")
@JsonClass(generateAdapter = true)
data class UserStatsEntity(
    @PrimaryKey val id: Int = 1,
    val xp: Int = 0,
    val streak: Int = 0,
    val longestStreak: Int = 0,
    val lastActiveDate: String = "", // "yyyy-MM-dd"
    val dailyGoal: Int = 5,
    val wordsLearnedToday: Int = 0
)
