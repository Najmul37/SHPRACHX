package com.example.data.database

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class PracticeSessionState(
    val category: String,       // "Noun", "Verb", "Adjective", "Other"
    val level: String,          // "ALL", "A1", "A2", "B1", "B2", "C1"
    val mode: String,           // "ARTICLE", "MEANING", "TYPED" etc.
    val isShuffle: Boolean,
    val wordIds: List<Int>,     // Ordered list of vocabulary IDs in the session
    val currentIndex: Int,      // Current question index
    val correctCount: Int,      // Number of correct answers so far
    val wrongIds: List<Int>,    // List of vocabulary IDs answered incorrectly
    val originalCount: Int,     // Total number of words at the start of session (before repeats)
    val isDifficultReview: Boolean = false, // True if we are reviewing mistakes
    val limitSize: String = "ALL" // "15", "30", "50", "ALL"
)
