package com.example.view

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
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
import com.example.data.database.buildArchivedCategorySets
import com.example.data.database.formatSerialNumber
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel

data class ArchiveSet(
    val typeName: String, // Noun, Verb, Adjective, Others
    val setNumber: Int,
    val words: List<VocabularyEntity>
)

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun DoneArchiveScreen(
    viewModel: GermanLingoViewModel,
    modifier: Modifier = Modifier
) {
    val allVocab by viewModel.allVocabulary.collectAsState()
    val isDark = LocalThemeIsDark.current

    // Filter archived words
    val archivedWords by remember {
        derivedStateOf {
            allVocab.filter { it.isArchived && !it.isDeleted }
        }
    }

    // Navigation drill down states: null means top-level folder
    var selectedLevelFolder by remember { mutableStateOf<String?>(null) }
    var selectedSetIndex by remember { mutableStateOf<Int?>(null) }

    // Search query inside set folder
    var searchQuery by remember { mutableStateOf("") }

    // Manual Practice details overlay state
    var isPracticeActive by remember { mutableStateOf(false) }

    // Dynamically structured level sets based on CEFR level and part of speech type
    val currentLevelSets by remember {
        derivedStateOf {
            val lvl = selectedLevelFolder
            if (lvl != null) {
                val verbSets = buildArchivedCategorySets(archivedWords, lvl, "Verb")
                    .mapIndexed { idx, words -> ArchiveSet("Verb", idx + 1, words) }
                val nounSets = buildArchivedCategorySets(archivedWords, lvl, "Noun")
                    .mapIndexed { idx, words -> ArchiveSet("Noun", idx + 1, words) }
                val adjSets = buildArchivedCategorySets(archivedWords, lvl, "Adjective")
                    .mapIndexed { idx, words -> ArchiveSet("Adjective", idx + 1, words) }
                val otherSets = buildArchivedCategorySets(archivedWords, lvl, "Others")
                    .mapIndexed { idx, words -> ArchiveSet("Others", idx + 1, words) }

                verbSets + nounSets + adjSets + otherSets
            } else {
                emptyList<ArchiveSet>()
            }
        }
    }

    Crossfade(
        targetState = Triple(selectedLevelFolder, selectedSetIndex, isPracticeActive),
        animationSpec = tween(300),
        label = "DoneArchiveNavigation"
    ) { (level, setIdx, practiceOn) ->

        if (practiceOn && level != null && setIdx != null) {
            // Flashcard Manual Practice overlay view
            if (setIdx < currentLevelSets.size) {
                ManualPracticeView(
                    words = currentLevelSets[setIdx].words,
                    viewModel = viewModel,
                    onGoBack = { isPracticeActive = false }
                )
            } else {
                isPracticeActive = false
            }
        } else if (level != null && setIdx != null) {
            // Words list Inside a 100-word Set
            if (setIdx < currentLevelSets.size) {
                val currentSet = currentLevelSets[setIdx]
                SetWordsView(
                    levelName = level,
                    currentSet = currentSet,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    onGoBack = { selectedSetIndex = null; searchQuery = "" },
                    onRestore = { viewModel.restoreWord(it) },
                    onStartPractice = { isPracticeActive = true }
                )
            } else {
                selectedSetIndex = null
            }
        } else if (level != null) {
            // Sets inside a level Folder View
            LevelSetsView(
                levelName = level,
                setsList = currentLevelSets,
                onGoBack = { selectedLevelFolder = null },
                onSetClick = { selectedSetIndex = it }
            )
        } else {
            // Root Archive Folder View (showing A1, A2, B1, B2, C1 folders)
            ArchiveRootView(
                totalCount = archivedWords.size,
                archivedWords = archivedWords,
                onGoBack = { viewModel.setScreen("home") },
                onFolderClick = { selectedLevelFolder = it }
            )
        }
    }
}

@Composable
fun ArchiveRootView(
    totalCount: Int,
    archivedWords: List<VocabularyEntity>,
    onGoBack: () -> Unit,
    onFolderClick: (String) -> Unit
) {
    val isDark = LocalThemeIsDark.current
    val levels = listOf("A1", "A2", "B1", "B2", "C1")

    Column(modifier = Modifier.fillMaxSize()) {
        // Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onGoBack,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (isDark) DuoDarkCard else DuoSoftGray)
                    .border(
                        width = 1.dp,
                        color = if (isDark) DuoDarkBorder else DuoLightGray,
                        shape = CircleShape
                    )
                    .testTag("archive_back_btn")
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
                    text = "Learned Vocabulary",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) DuoDarkText else DuoSlate
                )
                Text(
                    text = "$totalCount words securely learned long-term",
                    fontSize = 12.sp,
                    color = DuoGray
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Large Peaceful Archive Card Header
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (isDark) DuoDarkCard else DuoSoftGray.copy(alpha = 0.5f)
            ),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (isDark) DuoDarkBorder else DuoLightGray,
                    shape = RoundedCornerShape(20.dp)
                )
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .background(DuoGreen.copy(alpha = 0.15f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.FilterVintage,
                        contentDescription = "Peace Lotus Icon",
                        tint = DuoGreenDark,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Peaceful Memory Vault",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) Color.White else DuoSlate
                )
                Text(
                    text = "Learned words stay out of revisions to prevent stress and keep learning focused.",
                    fontSize = 12.sp,
                    color = DuoGray,
                    textAlign = TextAlign.Center,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(horizontal = 12.dp).padding(top = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "CEFR LEVEL DECK ARCHIVES",
            fontWeight = FontWeight.Black,
            fontSize = 11.sp,
            color = DuoGray,
            modifier = Modifier.padding(bottom = 12.dp, start = 4.dp)
        )

        // Folders list
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 20.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(
                items = levels,
                key = { level -> level },
                contentType = { "archive_level" }
            ) { level ->
                val levelWordsCount = archivedWords.count { it.cefrLevel.equals(level, ignoreCase = true) }

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDark) DuoDarkCard else DuoSoftGray
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(elevation = 2.dp, shape = RoundedCornerShape(16.dp))
                        .border(
                            width = 1.dp,
                            color = if (isDark) DuoDarkBorder else DuoLightGray,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable { onFolderClick(level) }
                        .testTag("archive_folder_level_$level")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = "Level folder",
                                tint = DuoYellow,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = "Level $level",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (isDark) DuoDarkText else DuoSlate
                                )
                                Text(
                                    text = "$levelWordsCount mastered words",
                                    fontSize = 12.sp,
                                    color = DuoGray,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.Default.NavigateNext,
                            contentDescription = "Forward link",
                            tint = DuoGray,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LevelSetsView(
    levelName: String,
    setsList: List<ArchiveSet>,
    onGoBack: () -> Unit,
    onSetClick: (Int) -> Unit
) {
    val isDark = LocalThemeIsDark.current

    Column(modifier = Modifier.fillMaxSize()) {
        // Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onGoBack,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (isDark) DuoDarkCard else DuoSoftGray)
                    .border(
                        width = 1.dp,
                        color = if (isDark) DuoDarkBorder else DuoLightGray,
                        shape = CircleShape
                    )
                    .testTag("archive_level_back_btn")
            ) {
                Icon(
                     imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                     contentDescription = "Go Back to level select",
                     tint = DuoGreenDark
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Text(
                    text = "Level $levelName Folder",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) DuoDarkText else DuoSlate
                )
                Text(
                    text = "${setsList.size} auto-sets found",
                    fontSize = 12.sp,
                    color = DuoGray
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (setsList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.FolderZip,
                        contentDescription = "Empty folder",
                        tint = DuoGray,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Folder is Empty",
                        fontWeight = FontWeight.Black,
                        color = DuoGray,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Mark words as Learned inside studies or manager to populate CEFR type sets!",
                        fontSize = 11.sp,
                        color = DuoGray,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp).padding(top = 4.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(
                    items = setsList,
                    key = { _, wordSet -> "${wordSet.typeName}_${wordSet.setNumber}" },
                    contentType = { _, _ -> "archive_set" }
                ) { index, wordSet ->
                    val completionPct = ((wordSet.words.size.toFloat() / 100f) * 100).toInt()
                    val isComplete = wordSet.words.size >= 100

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDark) DuoDarkCard else DuoSoftGray
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(elevation = 2.dp, shape = RoundedCornerShape(16.dp))
                            .border(
                                width = 1.dp,
                                color = if (isDark) DuoDarkBorder else DuoLightGray,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onSetClick(index) }
                            .testTag("set_card_${levelName}_${wordSet.typeName}_${wordSet.setNumber}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                // Dynamic background colors/icons depending on part of speech type
                                val (iconBgColor, iconTint, iconImage) = when (wordSet.typeName) {
                                    "Noun" -> Triple(DuoBlue.copy(alpha = 0.15f), DuoBlueDark, Icons.Default.Book)
                                    "Verb" -> Triple(DuoGreen.copy(alpha = 0.15f), DuoGreenDark, Icons.Default.DirectionsRun)
                                    "Adjective" -> Triple(DuoOrange.copy(alpha = 0.15f), DuoOrangeDark, Icons.Default.Palette)
                                    else -> Triple(DuoYellow.copy(alpha = 0.15f), DuoOrangeDark, Icons.Default.Category)
                                }

                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(iconBgColor, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = iconImage,
                                        contentDescription = "${wordSet.typeName} set icon",
                                        tint = iconTint,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column {
                                    Text(
                                        text = "${wordSet.typeName} Set ${wordSet.setNumber}",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (isDark) DuoDarkText else DuoSlate
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "${wordSet.words.size} / 100 words",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = DuoGray
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .background(
                                                    if (isComplete) DuoGreenLight else if (isDark) Color(0xFF2C3933) else Color(0xFFE8EFEA),
                                                    RoundedCornerShape(4.dp)
                                                )
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = if (isComplete) "100% COMPLETE" else "$completionPct% COMPLETE",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isComplete) DuoGreenDark else if (isDark) Color(0xFF81C784) else Color(0xFF2E7D32)
                                            )
                                        }
                                    }
                                }
                            }

                            Icon(
                                imageVector = Icons.Default.NavigateNext,
                                contentDescription = "Drilldown icon",
                                tint = DuoGray,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SetWordsView(
    levelName: String,
    currentSet: ArchiveSet,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onGoBack: () -> Unit,
    onRestore: (VocabularyEntity) -> Unit,
    onStartPractice: () -> Unit
) {
    val isDark = LocalThemeIsDark.current
    val wordsList = currentSet.words

    // Normalize search ignoring German articles "der", "die", "das"
    fun normalizeSearchTerm(text: String): String {
        return text.lowercase()
            .replace("der ", " ")
            .replace("die ", " ")
            .replace("das ", " ")
            .replace("\\s+".toRegex(), " ")
            .trim()
    }

    val serialById = remember(wordsList) {
        wordsList.mapIndexed { idx, word -> word.id to formatSerialNumber(idx + 1) }.toMap()
    }

    val filteredList by remember(wordsList, searchQuery) {
        derivedStateOf {
            val normQuery = normalizeSearchTerm(searchQuery)
            wordsList.filter { word ->
                val matchesGerman = if (normQuery.isEmpty()) true else {
                    normalizeSearchTerm(word.word).contains(normQuery)
                }
                val matchesEnglish = if (searchQuery.isEmpty()) true else {
                    word.englishMeaning.lowercase().contains(searchQuery.lowercase().trim())
                }
                val matchesBangla = if (searchQuery.isEmpty()) true else {
                    word.banglaMeaning.lowercase().contains(searchQuery.lowercase().trim())
                }
                matchesGerman || matchesEnglish || matchesBangla
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onGoBack,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (isDark) DuoDarkCard else DuoSoftGray)
                    .border(
                        width = 1.dp,
                        color = if (isDark) DuoDarkBorder else DuoLightGray,
                        shape = CircleShape
                    )
                    .testTag("archive_set_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Go back",
                    tint = DuoGreenDark
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$levelName ${currentSet.typeName} Set ${currentSet.setNumber}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) DuoDarkText else DuoSlate
                )
                Text(
                    text = "${filteredList.size} of ${wordsList.size} words shown",
                    fontSize = 11.sp,
                    color = DuoGray
                )
            }

            // Recall button right inside the toolbar!
            Button(
                onClick = onStartPractice,
                colors = ButtonDefaults.buttonColors(containerColor = DuoGreen),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(34.dp)
                    .testTag("manual_practice_btn")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.School,
                        contentDescription = "Recall icon",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "🧠 Recall",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }

        // Multilingual Search Input ignoring German articles
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search word in this set...", fontSize = 13.sp) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search set words icon",
                    tint = DuoGray,
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Clear search set words query",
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
                .testTag("set_search_input")
        )

        // List
        if (filteredList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No matching words found in this Set.",
                    fontWeight = FontWeight.Bold,
                    color = DuoGray,
                    fontSize = 13.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filteredList, key = { it.id }) { word ->
                    SetWordCard(
                        word = word,
                        serialNumber = serialById[word.id] ?: "",
                        isDark = isDark,
                        onRestoreClick = { onRestore(word) }
                    )
                }
            }
        }
    }
}

@Composable
fun SetWordCard(
    word: VocabularyEntity,
    serialNumber: String = "",
    isDark: Boolean,
    onRestoreClick: () -> Unit
) {
    val cardBgColor = if (isDark) Color(0xFF1E2622) else Color(0xFFF2F5F3)
    val cardBorderColor = if (isDark) Color(0xFF2C3933) else Color(0xFFD2DCD6)
    val textColor = if (isDark) Color.White else DuoSlate
    val greyLabelColor = if (isDark) Color(0xFFB0BEC5) else DuoGray
    val articleBgColor = if (isDark) Color(0xFF2C3E50) else DuoBlue.copy(alpha = 0.15f)
    val articleTextColor = if (isDark) Color(0xFF9EA7B0) else DuoBlueDark

    Card(
        colors = CardDefaults.cardColors(
            containerColor = cardBgColor
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .animateItemAppearance(key = "set_word_${word.id}")
            .fillMaxWidth()
            .shadow(elevation = 1.dp, shape = RoundedCornerShape(16.dp))
            .border(
                width = 1.dp,
                color = cardBorderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .testTag("set_word_card_${word.word}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                // German label
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (serialNumber.isNotEmpty()) {
                        Text(
                            text = serialNumber,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = greyLabelColor,
                            modifier = Modifier.testTag("set_word_serial_${word.id}")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    if (word.partOfSpeech.equals("Noun", ignoreCase = true) && word.article.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .background(articleBgColor, RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = word.article,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = articleTextColor
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = word.word,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        color = textColor
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Eng meaning
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "ENG: ", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = greyLabelColor)
                    Text(
                        text = word.englishMeaning,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }

                // Bangla meaning
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "BAN: ", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = greyLabelColor)
                    Text(
                        text = word.banglaMeaning,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DuoGreenDark
                    )
                }

                // "Learned permanently" Badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .background(
                            color = if (isDark) Color(0xFF27382F) else Color(0xFFE8EFEA),
                            shape = RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Archive,
                        contentDescription = "Archive Icon",
                        tint = if (isDark) Color(0xFF81C784) else Color(0xFF388E3C),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Learned permanently",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) Color(0xFF81C784) else Color(0xFF2E7D32)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Restore Button
            OutlinedButton(
                onClick = onRestoreClick,
                border = BorderStroke(1.dp, if (isDark) Color(0xFF81D4FA) else DuoBlue),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (isDark) Color(0xFF81D4FA) else DuoBlueDark
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .height(32.dp)
                    .testTag("restore_btn_${word.word}")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.SettingsBackupRestore,
                        contentDescription = "Restore icon",
                        tint = if (isDark) Color(0xFF81D4FA) else DuoBlueDark,
                        modifier = Modifier.size(12.dp)
                      )
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(
                          text = "Restore",
                          fontSize = 10.sp,
                          fontWeight = FontWeight.ExtraBold,
                          color = if (isDark) Color(0xFF81D4FA) else DuoBlueDark
                      )
                  }
              }
          }
      }
  }

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun ManualPracticeView(
    words: List<VocabularyEntity>,
    viewModel: GermanLingoViewModel,
    onGoBack: () -> Unit
) {
    val isDark = LocalThemeIsDark.current
    val isDebugMode by viewModel.isDebugMode.collectAsState()
    
    var currentIndex by remember { mutableStateOf(0) }
    var isFlipped by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val swipeOffset = remember(currentIndex) { mutableStateOf(0f) }
    
    val totalWords = words.size
    val activeWord = if (currentIndex < totalWords) words[currentIndex] else null
    val progressPercent = if (totalWords > 0) (currentIndex + 1).toFloat() / totalWords.toFloat() else 1f

    // Rotation animation
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "PracticeFlipCardRotation"
    )

    if (activeWord == null) {
        // LESSON/PRACTICE COMPLETE RECAP SCREEN
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(100.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(DuoGreen.copy(alpha = 0.15f), CircleShape)
                )
                Text(
                    text = "🏆",
                    fontSize = 54.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Recall Complete! 🧠",
                fontWeight = FontWeight.Black,
                fontSize = 24.sp,
                color = if (isDark) Color.White else DuoSlate,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Awesome! You completed quick revision of all ${words.size} words in this set.",
                fontSize = 14.sp,
                color = DuoGray,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 14.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = "SESSION RECAP",
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                color = DuoGray.copy(alpha = 0.8f),
                letterSpacing = 1.sp,
                modifier = Modifier.align(Alignment.Start).padding(bottom = 6.dp)
            )

            // Recap list of reviewed words
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(
                    items = words,
                    key = { it.id },
                    contentType = { "recap_word" }
                ) { vocab ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDark) DuoDarkCard else DuoSoftGray
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(16.dp))
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = vocab.word,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (isDark) Color.White else DuoSlate
                                )
                                Text(
                                    text = "${vocab.englishMeaning} | ${vocab.banglaMeaning}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = DuoGray,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .background(DuoBlue.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "RECALLED 🧠",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = DuoBlue
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            DuoButton(
                onClick = onGoBack,
                backgroundColor = DuoGreen,
                shadowColor = DuoGreenDark,
                modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .testTag("practice_done_btn")
            ) {
                Text(
                    text = "CONTINUE",
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp
                )
            }
        }
        return
    }

    // MAIN FULLSCREEN FLASHCARD
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. LESSON PROGRESS BAR HEADER WITH EXIT
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onGoBack,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("exit_lessons_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Exit Recall Tracker",
                    tint = if (isDark) DuoDarkText else DuoSlate
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Thin progress indicators
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isDark) DuoDarkBorder else DuoLightGray)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progressPercent)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DuoGreen)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = "${currentIndex + 1} of $totalWords",
                fontWeight = FontWeight.Black,
                color = if (isDark) DuoDarkText else DuoSlate,
                fontSize = 14.sp
            )
        }

        // 3. MAIN CARD VIEW LAYER
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 12.dp)
                .pointerInput(activeWord) {
                    detectHorizontalDragGestures(
                        onDragStart = { },
                        onDragEnd = {
                            val threshold = size.width * 0.25f // 25% of card width
                            if (swipeOffset.value < -threshold && currentIndex < totalWords - 1) {
                                coroutineScope.launch {
                                    animate(
                                        initialValue = swipeOffset.value,
                                        targetValue = -size.width.toFloat(),
                                        animationSpec = tween(durationMillis = 150, easing = FastOutLinearInEasing)
                                    ) { value, _ ->
                                        swipeOffset.value = value
                                    }
                                    isFlipped = false
                                    currentIndex++
                                }
                            } else if (swipeOffset.value > threshold && currentIndex > 0) {
                                coroutineScope.launch {
                                    animate(
                                        initialValue = swipeOffset.value,
                                        targetValue = size.width.toFloat(),
                                        animationSpec = tween(durationMillis = 150, easing = FastOutLinearInEasing)
                                    ) { value, _ ->
                                        swipeOffset.value = value
                                    }
                                    isFlipped = false
                                    currentIndex--
                                }
                            } else {
                                coroutineScope.launch {
                                    animate(
                                        initialValue = swipeOffset.value,
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioLowBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    ) { value, _ ->
                                        swipeOffset.value = value
                                    }
                                }
                            }
                        },
                        onDragCancel = {
                            coroutineScope.launch {
                                animate(
                                    initialValue = swipeOffset.value,
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) { value, _ ->
                                    swipeOffset.value = value
                                }
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            swipeOffset.value = swipeOffset.value + dragAmount
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = swipeOffset.value
                        rotationZ = (swipeOffset.value / 20f).coerceIn(-10f, 10f)
                        rotationY = rotation
                        cameraDistance = 12f * density
                    }
                    .shadow(
                        elevation = 6.dp,
                        shape = RoundedCornerShape(32.dp)
                    )
                    .background(
                        color = if (isDark) DuoDarkCard else DuoSoftGray,
                        shape = RoundedCornerShape(32.dp)
                    )
                    .border(
                        width = 3.dp,
                        color = if (isFlipped) DuoBlue else if (isDark) DuoDarkBorder else DuoLightGray,
                        shape = RoundedCornerShape(32.dp)
                    )
                    .clickable { isFlipped = !isFlipped }
                    .testTag("flip_vocab_card"),
                contentAlignment = Alignment.Center
            ) {
                // Front / Back rendering
                if (rotation <= 90f) {
                    // FRONT OF THE CARD
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(DuoOrange, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "CEFR ${activeWord.cefrLevel}",
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.5.sp
                                )
                            }
                            
                            Box(
                                modifier = Modifier
                                    .background(
                                        color = if (isDark) DuoDarkBorder else DuoSoftGray,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "${currentIndex + 1} / $totalWords",
                                    fontWeight = FontWeight.Black,
                                    color = DuoGray,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.5.sp
                                )
                            }
                        }

                        val frontText = when (activeWord.partOfSpeech.lowercase()) {
                            "noun" -> {
                                val nounInfo = NounHelper.getNounInfo(activeWord)
                                val artColor = if (isDark) nounInfo.genderColorDark else nounInfo.genderColorLight
                                androidx.compose.ui.text.buildAnnotatedString {
                                    if (nounInfo.article.isNotEmpty()) {
                                        withStyle(style = androidx.compose.ui.text.SpanStyle(color = artColor, fontWeight = FontWeight.Black)) {
                                            append(nounInfo.article)
                                        }
                                        append(" ")
                                    }
                                    withStyle(style = androidx.compose.ui.text.SpanStyle(color = if (isDark) Color.White else DuoSlate, fontWeight = FontWeight.Black)) {
                                        append(nounInfo.baseNoun)
                                    }
                                }
                            }
                            else -> {
                                androidx.compose.ui.text.buildAnnotatedString {
                                    withStyle(style = androidx.compose.ui.text.SpanStyle(color = if (isDark) Color.White else DuoSlate, fontWeight = FontWeight.Black)) {
                                        append(activeWord.word.trim())
                                    }
                                }
                            }
                        }

                        Text(
                            text = frontText, color = if (isDark) Color.White else DuoSlate,
                            fontSize = if (frontText.toString().length > 18) 26.sp else if (frontText.toString().length > 13) 32.sp else if (frontText.toString().length > 9) 38.sp else 44.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = if (frontText.toString().length > 18) 32.sp else if (frontText.toString().length > 13) 38.sp else if (frontText.toString().length > 9) 44.sp else 52.sp,
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .align(Alignment.CenterHorizontally)
                        )

                        IconButton(
                            onClick = { viewModel.speakGerman(activeWord.word) },
                            modifier = Modifier
                                .size(56.dp)
                                .background(DuoBlue.copy(alpha = 0.15f), CircleShape)
                                .border(1.5.dp, DuoBlue.copy(alpha = 0.4f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VolumeUp,
                                contentDescription = "Speak German",
                                tint = DuoBlue,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                } else {
                    // BACK OF THE CARD
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { rotationY = 180f }
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CEFR ${activeWord.cefrLevel} • ${activeWord.partOfSpeech.uppercase()}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = DuoGray,
                                letterSpacing = 0.5.sp
                            )
                            
                            IconButton(
                                onClick = { viewModel.speakGerman(activeWord.word) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VolumeUp,
                                    contentDescription = "Speak german back",
                                    tint = DuoBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            when (activeWord.partOfSpeech.lowercase()) {
                                "noun" -> {
                                    val nounInfo = NounHelper.getNounInfo(activeWord)
                                    val genderColor = if (isDark) nounInfo.genderColorDark else nounInfo.genderColorLight
                                    
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "Plural:",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Black,
                                                color = DuoGray,
                                                letterSpacing = 0.5.sp
                                            )
                                            Text(
                                                text = nounInfo.pluralForm,
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (isDark) Color.White else DuoSlate,
                                                textAlign = TextAlign.Center
                                            )
                                        }

                                        if (nounInfo.pluralPattern.isNotEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .background(color = genderColor.copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp))
                                                    .border(width = 1.dp, color = genderColor.copy(alpha = 0.25f), shape = RoundedCornerShape(8.dp))
                                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                            ) {
                                                Text(
                                                    text = nounInfo.pluralPattern,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = genderColor
                                                )
                                            }
                                        }

                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "EN:",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                color = DuoGray,
                                                letterSpacing = 1.sp
                                            )
                                            Text(
                                                text = nounInfo.englishMeaning,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDark) Color.White else DuoSlate,
                                                textAlign = TextAlign.Center
                                            )
                                            
                                            Spacer(modifier = Modifier.height(4.dp))
                                            
                                            Text(
                                                text = "BN:",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                color = DuoGray,
                                                letterSpacing = 1.sp
                                            )
                                            Text(
                                                text = nounInfo.banglaMeaning,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = DuoGreen,
                                                textAlign = TextAlign.Center
                                            )
                                        }

                                        if (nounInfo.exampleSentence.isNotEmpty()) {
                                            Divider(
                                                color = if (isDark) DuoDarkBorder else DuoLightGray,
                                                modifier = Modifier.padding(vertical = 4.dp).width(120.dp)
                                            )
                                            FlashcardExampleSection(
                                                sentence = nounInfo.exampleSentence,
                                                translation = nounInfo.exampleTranslation,
                                                isDark = isDark
                                            )
                                        }
                                    }
                                }
                                "verb" -> {
                                    val verbInfo = VerbHelper.getVerbInfo(activeWord)
                                    
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Prät.: ",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Black,
                                                color = DuoGray,
                                            )
                                            Text(
                                                text = verbInfo.praeteritum,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (isDark) Color.White else DuoSlate,
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Perf.: ",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Black,
                                                color = DuoGray,
                                            )
                                            Text(
                                                text = verbInfo.perfekt,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (isDark) Color.White else DuoSlate,
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            verbInfo.verbTypes.forEach { type ->
                                                val (bgColor: Color, textColor: Color, borderColor: Color) = when (type) {
                                                    "Regular Verb" -> Triple(DuoGreen.copy(alpha = 0.12f), DuoGreen, DuoGreen.copy(alpha = 0.25f))
                                                    "Irregular Verb" -> Triple(DuoOrange.copy(alpha = 0.12f), DuoOrangeDark, DuoOrange.copy(alpha = 0.25f))
                                                    "Trennbar" -> Triple(DuoBlue.copy(alpha = 0.12f), DuoBlue, DuoBlue.copy(alpha = 0.25f))
                                                    "Nicht trennbar" -> Triple(DuoGray.copy(alpha = 0.12f), DuoGray, DuoGray.copy(alpha = 0.25f))
                                                    "Reflexive Verb" -> Triple(Color(0xFF9C27B0).copy(alpha = 0.12f), Color(0xFF9C27B0), Color(0xFF9C27B0).copy(alpha = 0.25f))
                                                    else -> Triple(DuoGray.copy(alpha = 0.12f), DuoGray, DuoGray.copy(alpha = 0.25f))
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .background(color = bgColor, shape = RoundedCornerShape(8.dp))
                                                        .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                                ) {
                                                    Text(
                                                        text = type,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Black,
                                                        color = textColor
                                                    )
                                                }
                                            }
                                        }

                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = "EN:",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                color = DuoGray,
                                                letterSpacing = 1.sp
                                            )
                                            Text(
                                                text = verbInfo.englishMeaning,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDark) Color.White else DuoSlate,
                                                textAlign = TextAlign.Center
                                            )
                                            
                                            Spacer(modifier = Modifier.height(4.dp))
                                            
                                            Text(
                                                text = "BN:",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                color = DuoGray,
                                                letterSpacing = 1.sp
                                            )
                                            Text(
                                                text = verbInfo.banglaMeaning,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = DuoGreen,
                                                textAlign = TextAlign.Center
                                            )
                                        }

                                        GrammarNoteCard(
                                            vocab = activeWord,
                                            isDark = isDark,
                                            modifier = Modifier.padding(vertical = 4.dp)
                                        )

                                        if (verbInfo.exampleSentence.isNotEmpty()) {
                                            Divider(
                                                color = if (isDark) DuoDarkBorder else DuoLightGray,
                                                modifier = Modifier.padding(vertical = 4.dp).width(120.dp)
                                            )
                                            FlashcardExampleSection(
                                                sentence = verbInfo.exampleSentence,
                                                translation = verbInfo.exampleTranslation,
                                                isDark = isDark
                                            )
                                        }
                                    }
                                }
                                "adjective" -> {
                                    val adjInfo = AdjectiveHelper.getAdjectiveInfo(activeWord)
                                    
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Pos.: ",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Black,
                                                color = DuoGray,
                                            )
                                            Text(
                                                text = adjInfo.positive,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (isDark) Color.White else DuoSlate,
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Comp.: ",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Black,
                                                color = DuoGray,
                                            )
                                            Text(
                                                text = adjInfo.comparative,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (isDark) Color.White else DuoSlate,
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Sup.: ",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Black,
                                                color = DuoGray,
                                            )
                                            Text(
                                                text = adjInfo.superlative,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (isDark) Color.White else DuoSlate,
                                            )
                                        }

                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = "EN:",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                color = DuoGray,
                                                letterSpacing = 1.sp
                                            )
                                            Text(
                                                text = adjInfo.englishMeaning,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDark) Color.White else DuoSlate,
                                                textAlign = TextAlign.Center
                                            )
                                            
                                            Spacer(modifier = Modifier.height(4.dp))
                                            
                                            Text(
                                                text = "BN:",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                color = DuoGray,
                                                letterSpacing = 1.sp
                                            )
                                            Text(
                                                text = adjInfo.banglaMeaning,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = DuoGreen,
                                                textAlign = TextAlign.Center
                                            )
                                        }

                                        if (adjInfo.exampleSentence.isNotEmpty()) {
                                            Divider(
                                                color = if (isDark) DuoDarkBorder else DuoLightGray,
                                                modifier = Modifier.padding(vertical = 4.dp).width(120.dp)
                                            )
                                            FlashcardExampleSection(
                                                sentence = adjInfo.exampleSentence,
                                                translation = adjInfo.exampleTranslation,
                                                isDark = isDark
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    Text(
                                        text = "EN:",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        color = DuoGray,
                                        letterSpacing = 1.sp
                                    )
                                    Text(
                                        text = activeWord.englishMeaning,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDark) Color.White else DuoSlate,
                                        textAlign = TextAlign.Center
                                    )
                                    
                                    Spacer(modifier = Modifier.height(14.dp))
                                    
                                    Text(
                                        text = "BN:",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        color = DuoGray,
                                        letterSpacing = 1.sp
                                    )
                                    Text(
                                        text = activeWord.banglaMeaning,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = DuoGreen,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                            
                            if (activeWord.exampleSentence.isNotEmpty() && activeWord.partOfSpeech.lowercase() != "verb" && activeWord.partOfSpeech.lowercase() != "adjective" && activeWord.partOfSpeech.lowercase() != "noun") {
                                Spacer(modifier = Modifier.height(16.dp))
                                Divider(
                                    color = if (isDark) DuoDarkBorder else DuoLightGray,
                                    modifier = Modifier.padding(bottom = 8.dp).width(140.dp)
                                )
                                FlashcardExampleSection(
                                    sentence = activeWord.exampleSentence,
                                    translation = activeWord.exampleTranslation.ifEmpty { activeWord.exampleTranslationBangla },
                                    isDark = isDark
                                )
                            }
                        }

                        // Tap to Flip Back helper text removed to save space and prevent overflow
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(0.1f))

        // 4. ACTION INTERFACE AREA
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = isFlipped,
                transitionSpec = {
                    fadeIn(animationSpec = tween(150)) with fadeOut(animationSpec = tween(150))
                },
                label = "PracticeActionArea"
            ) { flippedState ->
                if (!flippedState) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        DuoButton(
                            onClick = { isFlipped = true },
                            backgroundColor = DuoBlue,
                            shadowColor = DuoBlueDark,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reveal_meaning_button")
                        ) {
                            Text(
                                text = "REVEAL MEANING",
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                } else {
                    // Recall mode - Single Next Card action button
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        DuoButton(
                            onClick = { 
                                isFlipped = false
                                currentIndex++
                            },
                            backgroundColor = DuoGreen,
                            shadowColor = DuoGreenDark,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("recall_next_card_button")
                        ) {
                            Text(
                                text = "NEXT CARD",
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlashcardExampleSection(
    sentence: String,
    translation: String,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }
    var hasVisualOverflow by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Z.B:",
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            color = DuoGray,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(bottom = 2.dp)
        )

        // German Sentence with proper wrap and line limits
        Text(
            text = sentence,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            fontStyle = FontStyle.Italic,
            color = if (isDark) Color.White else DuoSlate,
            textAlign = TextAlign.Center,
            lineHeight = 16.sp,
            maxLines = if (isExpanded) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { textLayoutResult ->
                if (!isExpanded) {
                    hasVisualOverflow = textLayoutResult.hasVisualOverflow || textLayoutResult.lineCount > 2
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
        )

        // Translation shown under it
        if (translation.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = translation,
                fontSize = 11.sp,
                color = DuoGray,
                textAlign = TextAlign.Center,
                lineHeight = 14.sp,
                maxLines = if (isExpanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
            )
        }

        // Small Show More / Show Less trigger
        if (hasVisualOverflow) {
            Text(
                text = if (isExpanded) "Show less" else "Show more",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = DuoBlue,
                modifier = Modifier
                    .padding(top = 4.dp, bottom = 2.dp)
                    .clickable { isExpanded = !isExpanded }
            )
        }
    }
}
