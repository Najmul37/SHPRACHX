package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass

@Entity(tableName = "folders")
@JsonClass(generateAdapter = true)
data class FolderEntity(
    @PrimaryKey val id: String, // UUID String
    val name: String,
    val userId: String = "", // Firebase UID or "" for anonymous/local
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
