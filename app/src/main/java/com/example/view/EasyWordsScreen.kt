package com.example.view

import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.example.ui.theme.LocalThemeIsDark
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.VocabularyEntity
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EasyWordsScreen(
    viewModel: GermanLingoViewModel,
    modifier: Modifier = Modifier
) {
    val allVocab by viewModel.allVocabulary.collectAsState()
    val isDark = LocalThemeIsDark.current

    // Filter out learned words that are rated "easy" and not archived yet
    val easyWords by remember {
        derivedStateOf {
            allVocab.filter { it.difficultyRating == "easy" && !it.isArchived }
        }
    }

    // Search query input state
    var searchQuery by remember { mutableStateOf("") }

    // Selected Part of Speech filter
    var selectedPartOfSpeech by remember { mutableStateOf("ALL") }

    // Selected Topic filter
    var selectedTopic by remember { mutableStateOf("ALL") }

    // Grouping selection ("none", "level", "category")
    var groupingMode by remember { mutableStateOf("level") } // "none", "level", "category"

    // Helper functions for search matching
    fun normalizeSearchTerm(text: String): String {
        return text.lowercase()
            .replace("der ", " ")
            .replace("die ", " ")
            .replace("das ", " ")
            .replace("\\s+".toRegex(), " ")
            .trim()
    }

    // Apply queries, filtering and search
    val filteredWords by remember {
        derivedStateOf {
            val normQuery = normalizeSearchTerm(searchQuery)
            easyWords.filter { word ->
                val matchesGerman = if (normQuery.isEmpty()) true else {
                    normalizeSearchTerm(word.word).contains(normQuery)
                }
                val matchesEnglish = if (searchQuery.isEmpty()) true else {
                    word.englishMeaning.lowercase().contains(searchQuery.lowercase().trim())
                }
                val matchesBangla = if (searchQuery.isEmpty()) true else {
                    word.banglaMeaning.lowercase().contains(searchQuery.lowercase().trim())
                }
                val matchesSearch = matchesGerman || matchesEnglish || matchesBangla

                val matchesPOS = if (selectedPartOfSpeech == "ALL") {
                    true
                } else if (selectedPartOfSpeech.equals("Other", ignoreCase = true) || selectedPartOfSpeech.equals("Others", ignoreCase = true)) {
                    !word.partOfSpeech.equals("Noun", ignoreCase = true) &&
                    !word.partOfSpeech.equals("Verb", ignoreCase = true) &&
                    !word.partOfSpeech.equals("Adjective", ignoreCase = true)
                } else {
                    word.partOfSpeech.equals(selectedPartOfSpeech, ignoreCase = true)
                }

                val matchesTopic = if (selectedTopic == "ALL") true else {
                    word.topic.equals(selectedTopic, ignoreCase = true)
                }

                matchesSearch && matchesPOS && matchesTopic
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Top Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { viewModel.setScreen("home") },
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (isDark) DuoDarkCard else DuoSoftGray)
                    .border(
                        width = 1.dp,
                        color = if (isDark) DuoDarkBorder else DuoLightGray,
                        shape = CircleShape
                    )
                    .testTag("easy_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Go Back home",
                    tint = DuoGreenDark
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Text(
                    text = "Easy Words Folder",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) DuoDarkText else DuoSlate
                )
                Text(
                    text = "${easyWords.size} words waiting for mastery",
                    fontSize = 12.sp,
                    color = DuoGray
                )
            }
        }

        // Search text field
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search German, Eng, Bangla...", fontSize = 13.sp) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search icon",
                    tint = DuoGray,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Clear search query",
                            tint = DuoGray,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = DuoBlue,
                unfocusedBorderColor = if (isDark) DuoDarkBorder else DuoLightGray,
                focusedContainerColor = if (isDark) DuoDarkCard else DuoSoftGray,
                unfocusedContainerColor = if (isDark) DuoDarkCard else DuoSoftGray,
                focusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                unfocusedTextColor = if (isDark) DuoDarkText else DuoSlate
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .testTag("easy_search_input")
        )

        // Toggles & Filters Row
        Text(
            text = "Group By:",
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            color = DuoGray,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val modes = listOf("level" to "CEFR Level", "category" to "Category", "none" to "Plain List")
            modes.forEach { (modeKey, label) ->
                val isSelected = groupingMode == modeKey
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isSelected) DuoBlue.copy(alpha = 0.15f) else if (isDark) DuoDarkCard else DuoSoftGray
                        )
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) DuoBlue else if (isDark) DuoDarkBorder else DuoLightGray,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { groupingMode = modeKey }
                        .testTag("group_mode_$modeKey"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) DuoBlueDark else DuoGray
                    )
                }
            }
        }

        // Horizontal filter section for Part of Speech
        Text(
            text = "Part of Speech Filter:",
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            color = DuoGray,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val parts = listOf("ALL", "Noun", "Verb", "Adjective", "Other")
            parts.forEach { part ->
                val isSelected = selectedPartOfSpeech == part
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (isSelected) DuoGreen.copy(alpha = 0.12f) else if (isDark) DuoDarkCard else DuoSoftGray
                        )
                        .border(
                            width = 1.dp,
                            color = if (isSelected) DuoGreen else if (isDark) DuoDarkBorder else DuoLightGray,
                            shape = RoundedCornerShape(20.dp)
                        )
                        .clickable { selectedPartOfSpeech = part }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("pos_filter_$part"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = part,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) DuoGreenDark else DuoGray
                    )
                }
            }
        }

        // Horizontal filter section for Topic/Category
        Text(
            text = "Category Filter:",
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            color = DuoGray,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val topics = listOf("ALL", "Food", "Health", "Travel", "Education", "Daily Life", "General")
            topics.forEach { topic ->
                val isSelected = selectedTopic == topic
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (isSelected) DuoOrange.copy(alpha = 0.12f) else if (isDark) DuoDarkCard else DuoSoftGray
                        )
                        .border(
                            width = 1.dp,
                            color = if (isSelected) DuoOrange else if (isDark) DuoDarkBorder else DuoLightGray,
                            shape = RoundedCornerShape(20.dp)
                        )
                        .clickable { selectedTopic = topic }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("topic_filter_$topic"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = topic,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) DuoOrangeDark else DuoGray
                    )
                }
            }
        }

        // Words list or Grouped list
        if (filteredWords.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = "Empty folder",
                        tint = DuoGray,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No matching easy words found",
                        fontWeight = FontWeight.Bold,
                        color = DuoGray,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Rate words as EASY during sessions to place them here!",
                        color = DuoGray.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 4.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                when (groupingMode) {
                    "level" -> {
                        val groupedByLevel = filteredWords.groupBy { it.cefrLevel }.toSortedMap()
                        groupedByLevel.forEach { (level, words) ->
                            stickyHeader {
                                LevelHeader(level = level)
                            }
                            items(
                                items = words,
                                key = { it.id },
                                contentType = { "easy_word" }
                            ) { word ->
                                EasyWordItemCard(
                                    word = word,
                                    isDark = isDark,
                                    onNotAgainTap = { viewModel.archiveWord(word) }
                                )
                            }
                        }
                    }
                    "category" -> {
                        val groupedByCategory = filteredWords.groupBy { it.topic }
                        groupedByCategory.forEach { (category, words) ->
                            stickyHeader {
                                CategoryHeader(category = category)
                            }
                            items(
                                items = words,
                                key = { it.id },
                                contentType = { "easy_word" }
                            ) { word ->
                                EasyWordItemCard(
                                    word = word,
                                    isDark = isDark,
                                    onNotAgainTap = { viewModel.archiveWord(word) }
                                )
                            }
                        }
                    }
                    else -> {
                        items(
                            items = filteredWords,
                            key = { it.id },
                            contentType = { "easy_word" }
                        ) { word ->
                            EasyWordItemCard(
                                word = word,
                                isDark = isDark,
                                    onNotAgainTap = { viewModel.archiveWord(word) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LevelHeader(level: String) {
    val isDark = LocalThemeIsDark.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isDark) DuoDarkBg else DuoNaturalBg)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .background(DuoBlue.copy(alpha = 0.2f), RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = level,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                color = DuoBlueDark
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "CEFR Level $level",
            fontSize = 12.sp,
            fontWeight = FontWeight.Black,
            color = DuoGray
        )
    }
}

@Composable
fun CategoryHeader(category: String) {
    val isDark = LocalThemeIsDark.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isDark) DuoDarkBg else DuoNaturalBg)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Category,
            contentDescription = "Topic Category",
            tint = DuoOrange,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = category.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            color = DuoGray,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
fun EasyWordItemCard(
    word: VocabularyEntity,
    isDark: Boolean,
    onNotAgainTap: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray
        ),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .animateItemAppearance(key = "easy_word_${word.id}")
            .fillMaxWidth()
            .shadow(elevation = 2.dp, shape = RoundedCornerShape(24.dp))
            .border(
                width = 1.dp,
                color = if (isDark) DuoDarkBorder else DuoLightGray,
                shape = RoundedCornerShape(24.dp)
            )
            .testTag("easy_word_card_${word.word}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                // Word and Article
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (word.partOfSpeech.equals("Noun", ignoreCase = true) && word.article.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .background(DuoBlue.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = word.article,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = DuoBlueDark
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }

                    Text(
                        text = word.word,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isDark) Color.White else DuoSlate
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Eng meaning
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "ENG: ",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = DuoGray
                    )
                    Text(
                        text = word.englishMeaning,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) DuoDarkText else DuoSlate
                    )
                }

                // Bangla meaning
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "BAN: ",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = DuoGray
                    )
                    Text(
                        text = word.banglaMeaning,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = DuoGreenDark
                    )
                }

                // Small example sentence snippet
                if (word.exampleSentence.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "e.g., " + word.exampleSentence,
                        fontSize = 10.sp,
                        color = DuoGray.copy(alpha = 0.8f),
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            // tactile "Not Again" Button
            Button(
                onClick = onNotAgainTap,
                colors = ButtonDefaults.buttonColors(
                    containerColor = DuoBlue
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .height(34.dp)
                    .testTag("not_again_btn_${word.word}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Mastered check icon",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Not Again",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}
