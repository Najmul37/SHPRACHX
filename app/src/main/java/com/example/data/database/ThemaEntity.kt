package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass

@Entity(tableName = "themas")
@JsonClass(generateAdapter = true)
data class ThemaEntity(
    @PrimaryKey val themaId: String,
    val cefrLevel: String,
    val themaNumber: Int,
    val themaName: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)
