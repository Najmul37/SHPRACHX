package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Types
import com.squareup.moshi.Moshi
import java.util.UUID

@Entity(tableName = "notes")
@JsonClass(generateAdapter = true)
data class NoteEntity(
    @PrimaryKey val id: String, // UUID String
    val folderId: String,       // ID of folder, or "root" for uncategorized
    val title: String,
    val content: String,        // Serialized list of NoteBlocks in JSON format
    val userId: String = "",    // Firebase UID or "" for anonymous/local
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false
)

@JsonClass(generateAdapter = true)
data class NoteBlock(
    val id: String = UUID.randomUUID().toString(),
    val type: String = "TEXT", // "TEXT", "TABLE", "QUOTE", "BULLET", "NUMBERED"
    val text: String = "",
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val textColor: String = "DEFAULT", // "DEFAULT", "GREEN", "BLUE", "ORANGE", "RED", "YELLOW"
    val highlightColor: String = "NONE", // "NONE", "YELLOW", "GREEN", "BLUE", "RED"
    val fontSize: Int = 16, // sp
    val alignment: String = "LEFT", // "LEFT", "CENTER", "RIGHT"
    // List of rows, where each row is a list of column strings for editable tables
    val tableRows: List<List<String>> = emptyList()
)

object NoteSerializer {
    private val moshi = Moshi.Builder().build()
    private val blockListType = Types.newParameterizedType(List::class.java, NoteBlock::class.java)
    private val blockListAdapter = moshi.adapter<List<NoteBlock>>(blockListType)

    fun serializeBlocks(blocks: List<NoteBlock>): String {
        return try {
            blockListAdapter.toJson(blocks)
        } catch (e: Exception) {
            "[]"
        }
    }

    fun deserializeBlocks(jsonString: String?): List<NoteBlock> {
        if (jsonString.isNullOrBlank()) return emptyList()
        return try {
            blockListAdapter.fromJson(jsonString) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }
}
