package com.example.view

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.VocabularyEntity
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun VocabularyManagerScreen(
    viewModel: GermanLingoViewModel,
    modifier: Modifier = Modifier
) {
    val isDark = LocalThemeIsDark.current
    
    // Sub-Tabs within the Manager Screen: "list" (active curation list), "import" (paste utility)
    var activeSubTab by remember { mutableStateOf("list") }

    val sharedSearchQuery by viewModel.managerSearchQuery.collectAsState()
    val vocabToEditFromDuplicate by viewModel.editingVocabFromDuplicate.collectAsState()

    LaunchedEffect(sharedSearchQuery) {
        if (sharedSearchQuery.isNotEmpty()) {
            activeSubTab = "list"
        }
    }

    LaunchedEffect(vocabToEditFromDuplicate) {
        if (vocabToEditFromDuplicate != null) {
            activeSubTab = "list"
        }
    }
    
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (isDark) DuoDarkBg else DuoNaturalBg)
    ) {
        // High-Fidelity Header Row
        Surface(
            color = if (isDark) DuoDarkSurface else DuoSoftGray,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(DuoGreen.copy(alpha = 0.15f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("📚", fontSize = 22.sp)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Vocab Manager",
                                fontWeight = FontWeight.Black,
                                fontSize = 18.sp,
                                color = if (isDark) Color.White else DuoSlate
                            )
                            Text(
                                text = "Browse, Edit, and Curate vocabulary",
                                fontSize = 10.sp,
                                color = DuoGray
                            )
                        }
                    }
                    
                    // Cloud status indicator
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = DuoGreen.copy(alpha = 0.15f),
                        modifier = Modifier.border(1.dp, DuoGreen.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("☁️ synced", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = DuoGreenDark)
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(12.dp))
                
                // Top Custom Toggle Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDark) DuoDarkBg else DuoSoftGray, RoundedCornerShape(24.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TabToggleButton(
                        text = "📙 VOCABULARY LIST",
                        isSelected = activeSubTab == "list",
                        onClick = { activeSubTab = "list" },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("subtab_list_btn"),
                        isDark = isDark
                    )
                    TabToggleButton(
                        text = "📥 IMPORT UTILITY",
                        isSelected = activeSubTab == "import",
                        onClick = { activeSubTab = "import" },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("subtab_import_btn"),
                        isDark = isDark
                    )
                }
            }
        }
        HorizontalDivider(color = if (isDark) DuoDarkBorder else DuoLightGray, thickness = 1.dp)
        
        // Inner Container Content
        Box(modifier = Modifier.weight(1f)) {
            Crossfade(targetState = activeSubTab, label = "vocab_sub_crossfade") { tab ->
                when (tab) {
                    "list" -> VocabularyListView(viewModel = viewModel, isDark = isDark)
                    "import" -> AddVocabularyScreen(viewModel = viewModel) // Reuse pre-existing import utility
                }
            }
        }
    }
}

@Composable
fun TabToggleButton(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDark: Boolean
) {
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) {
            if (isDark) DuoDarkCard else DuoSoftGray
        } else {
            Color.Transparent
        },
        label = "tab_toggle_bg"
    )
    val contentColor = if (isSelected) {
        if (isDark) Color.White else DuoSlate
    } else {
        DuoGray
    }
    
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(backgroundColor)
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 11.sp,
            color = contentColor,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun VocabularyListView(
    viewModel: GermanLingoViewModel,
    isDark: Boolean
) {
    // Collect database updates reactively
    val vocabList by viewModel.allVocabulary.collectAsState()
    val allThemas by viewModel.allThemas.collectAsState()
    val allVocabThemaLinks by viewModel.allVocabThemaLinks.collectAsState()

    val sharedSearchQuery by viewModel.managerSearchQuery.collectAsState()
    val vocabToEditFromDuplicate by viewModel.editingVocabFromDuplicate.collectAsState()
    
    // REDESIGNED selection states: start with level "ALL" and category "ALL" pre-selected beautifully!
    var selectedLevel by remember { mutableStateOf<String>("ALL") }
    var selectedCategory by remember { mutableStateOf<String>("ALL") }
    var selectedTopic by remember { mutableStateOf<String>("ALL") }

    val allTopics by remember {
        derivedStateOf {
            val originalTopics = vocabList.map { it.topic }.filter { it.isNotEmpty() && !it.equals("General", ignoreCase = true) }.distinct().sorted()
            if (selectedCategory == "Verb") {
                listOf("ALL", "Akk", "Dat", "Ref", "Gen", "Akk+Dat", "Trennbar", "Irregular") + originalTopics
            } else {
                listOf("ALL") + originalTopics
            }
        }
    }
    
    // Dialog States
    var isDeleteConfirmOpen by remember { mutableStateOf(false) }
    var vocabToDelete by remember { mutableStateOf<VocabularyEntity?>(null) }
    var selectedVocabForDetail by remember { mutableStateOf<VocabularyEntity?>(null) }
    
    // Scroll States for selectors
    val levelRowScrollState = rememberScrollState()
    val categoryRowScrollState = rememberScrollState()
    
    var isEditModalOpen by remember { mutableStateOf(false) }
    var vocabToEdit by remember { mutableStateOf<VocabularyEntity?>(null) }

    // Dynamic CEFR Level counts filtered by the selected Category
    val levelCounts by remember {
        derivedStateOf {
            val counts = mutableMapOf<String, Int>()
            val filteredByCat = if (selectedCategory == "ALL") {
                vocabList
            } else {
                vocabList.filter { vocab ->
                    when (selectedCategory) {
                        "Noun" -> vocab.partOfSpeech.equals("Noun", ignoreCase = true)
                        "Verb" -> vocab.partOfSpeech.equals("Verb", ignoreCase = true)
                        "Adjective" -> vocab.partOfSpeech.equals("Adjective", ignoreCase = true)
                        "Others" -> !vocab.partOfSpeech.equals("Noun", ignoreCase = true) &&
                                    !vocab.partOfSpeech.equals("Verb", ignoreCase = true) &&
                                    !vocab.partOfSpeech.equals("Adjective", ignoreCase = true)
                        else -> true
                    }
                }
            }
            counts["ALL"] = filteredByCat.size
            listOf("A1", "A2", "B1", "B2", "C1").forEach { lvl ->
                counts[lvl] = filteredByCat.count { it.cefrLevel.equals(lvl, ignoreCase = true) }
            }
            counts
        }
    }

    // Dynamic Category counts filtered by the selected CEFR Level
    val categoryCounts by remember {
        derivedStateOf {
            val filteredByLvl = if (selectedLevel == "ALL") {
                vocabList
            } else {
                vocabList.filter { it.cefrLevel.equals(selectedLevel, ignoreCase = true) }
            }
            mapOf(
                "ALL" to filteredByLvl.size,
                "Noun" to filteredByLvl.count { it.partOfSpeech.equals("Noun", ignoreCase = true) },
                "Verb" to filteredByLvl.count { it.partOfSpeech.equals("Verb", ignoreCase = true) },
                "Adjective" to filteredByLvl.count { it.partOfSpeech.equals("Adjective", ignoreCase = true) },
                "Others" to filteredByLvl.count {
                    !it.partOfSpeech.equals("Noun", ignoreCase = true) &&
                    !it.partOfSpeech.equals("Verb", ignoreCase = true) &&
                    !it.partOfSpeech.equals("Adjective", ignoreCase = true)
                }
            )
        }
    }
    
    var searchQuery by remember { mutableStateOf("") }

    // Sync search query state from viewmodel
    LaunchedEffect(sharedSearchQuery) {
        searchQuery = sharedSearchQuery
    }

    // Reactively open edit dialog when triggering from duplicate save panel
    LaunchedEffect(vocabToEditFromDuplicate) {
        vocabToEditFromDuplicate?.let { duplicateVocab ->
            vocabToEdit = duplicateVocab
            isEditModalOpen = true
            viewModel.editingVocabFromDuplicate.value = null
        }
    }
    
    // Grouped lists for search across all folders automatically
    val searchResultsByFolder by remember {
        derivedStateOf {
            if (searchQuery.isBlank()) {
                null
            } else {
                val queryTerm = searchQuery.trim()
                val normalizedQuery = com.example.data.database.normalizeGermanWord(queryTerm)
                val now = System.currentTimeMillis()
                
                // Build the base set of vocabulary to search over (always search globally, including archived)
                val baseToSearch = vocabList
                
                val matchingItems = baseToSearch.filter { vocab ->
                    val normWord = com.example.data.database.normalizeGermanWord(vocab.word)
                    vocab.word.contains(queryTerm, ignoreCase = true) ||
                    normWord.contains(queryTerm, ignoreCase = true) ||
                    vocab.word.contains(normalizedQuery, ignoreCase = true) ||
                    normWord.contains(normalizedQuery, ignoreCase = true) ||
                    vocab.englishMeaning.contains(queryTerm, ignoreCase = true) ||
                    vocab.banglaMeaning.contains(queryTerm, ignoreCase = true) ||
                    vocab.topic.contains(queryTerm, ignoreCase = true)
                }
                
                mapOf(
                    "confused" to matchingItems.filter { it.isConfused && !it.isArchived },
                    "due" to matchingItems.filter { it.isLearned && !it.isArchived && it.nextReviewTimestamp <= now },
                    "mastered" to matchingItems.filter { it.isLearned && !it.isArchived && !it.isConfused },
                    "all" to matchingItems.filter { !it.isLearned && !it.isConfused && !it.isArchived },
                    "archived" to matchingItems.filter { it.isArchived }
                )
            }
        }
    }
    
    // Filter logic based on select Level and Category for non-searching view
    val activeFilteredList by remember {
        derivedStateOf {
            vocabList.filter { vocab ->
                if (vocab.isArchived) return@filter false
                val matchesLevel = if (selectedLevel == "ALL") true else vocab.cefrLevel.equals(selectedLevel, ignoreCase = true)
                val matchesCategory = if (selectedCategory == "ALL") true else when (selectedCategory) {
                    "Noun" -> vocab.partOfSpeech.equals("Noun", ignoreCase = true)
                    "Verb" -> vocab.partOfSpeech.equals("Verb", ignoreCase = true)
                    "Adjective" -> vocab.partOfSpeech.equals("Adjective", ignoreCase = true)
                    "Others" -> !vocab.partOfSpeech.equals("Noun", ignoreCase = true) &&
                                !vocab.partOfSpeech.equals("Verb", ignoreCase = true) &&
                                !vocab.partOfSpeech.equals("Adjective", ignoreCase = true)
                    else -> true
                }
                val matchesTopic = if (selectedTopic == "ALL") {
                    true
                } else if (selectedCategory == "Verb" && listOf("Akk", "Dat", "Ref", "Gen", "Akk+Dat", "Trennbar", "Irregular").contains(selectedTopic)) {
                    try {
                        when (selectedTopic) {
                            "Akk" -> {
                                val hasAkkInForm = vocab.grammarForm.contains("Akk", ignoreCase = true)
                                val hasAkkNote = GrammarNotesSystem.getGrammarNote(vocab)?.case == "Akk"
                                val hasAkkVerbHelper = VerbHelper.getVerbInfo(vocab).grammarNotes.any { it.case == "Akk" }
                                hasAkkInForm || hasAkkNote || hasAkkVerbHelper
                            }
                            "Dat" -> {
                                val hasDatInForm = vocab.grammarForm.contains("Dat", ignoreCase = true)
                                val hasDatNote = GrammarNotesSystem.getGrammarNote(vocab)?.case == "Dat"
                                val hasDatVerbHelper = VerbHelper.getVerbInfo(vocab).grammarNotes.any { it.case == "Dat" }
                                hasDatInForm || hasDatNote || hasDatVerbHelper
                            }
                            "Ref" -> {
                                val wordPos = vocab.word.trim().lowercase()
                                val wordHasSich = wordPos.contains("sich")
                                val isRefNote = GrammarNotesSystem.getGrammarNote(vocab)?.isReflexive == true
                                val isRefVerbHelper = VerbHelper.getVerbInfo(vocab).verbTypes.contains("Reflexive Verb")
                                wordHasSich || isRefNote || isRefVerbHelper
                            }
                            "Gen" -> {
                                vocab.grammarForm.contains("Gen", ignoreCase = true) || vocab.grammarForm.contains("Genitiv", ignoreCase = true)
                            }
                            "Akk+Dat" -> {
                                val hasAkk = vocab.grammarForm.contains("Akk", ignoreCase = true) || 
                                             GrammarNotesSystem.getGrammarNote(vocab)?.case == "Akk" || 
                                             VerbHelper.getVerbInfo(vocab).grammarNotes.any { it.case == "Akk" }
                                val hasDat = vocab.grammarForm.contains("Dat", ignoreCase = true) || 
                                             GrammarNotesSystem.getGrammarNote(vocab)?.case == "Dat" || 
                                             VerbHelper.getVerbInfo(vocab).grammarNotes.any { it.case == "Dat" }
                                val hasBothInForm = vocab.grammarForm.contains("Akk", ignoreCase = true) && vocab.grammarForm.contains("Dat", ignoreCase = true)
                                hasBothInForm || (hasAkk && hasDat)
                            }
                            "Trennbar" -> {
                                VerbHelper.getVerbInfo(vocab).verbTypes.contains("Trennbar")
                            }
                            "Irregular" -> {
                                VerbHelper.getVerbInfo(vocab).verbTypes.contains("Irregular Verb")
                            }
                            else -> false
                        }
                    } catch (e: Exception) {
                        false
                    }
                } else {
                    vocab.topic.equals(selectedTopic, ignoreCase = true)
                }
                matchesLevel && matchesCategory && matchesTopic
            }
        }
    }
    
    var isSearchActive by remember { mutableStateOf(false) }

    // Sync search query state from viewmodel
    LaunchedEffect(sharedSearchQuery) {
        searchQuery = sharedSearchQuery
        if (sharedSearchQuery.isNotEmpty()) {
            isSearchActive = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky Selection Header: Levels & Category Selector + Search Bar with polished styling
            Surface(
                color = if (isDark) DuoDarkSurface else DuoSoftGray,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Modern Floating Search Experience trigger (Samsung Finder / Spotify style)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .shadow(2.dp, CircleShape)
                            .clip(CircleShape)
                            .background(if (isDark) DuoDarkBg else PaletteAstroBound)
                            .border(
                                width = 1.dp,
                                color = if (isDark) DuoDarkBorder else DuoLightGray,
                                shape = CircleShape
                            )
                            .clickable { isSearchActive = true }
                            .padding(horizontal = 16.dp)
                            .testTag("vocabulary_search_field"),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search Icon",
                                    tint = DuoGreen,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = if (searchQuery.isNotEmpty()) searchQuery else "Search German, English, Bangla, or Topic...",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (searchQuery.isNotEmpty()) (if (isDark) DuoDarkText else DuoSlate) else DuoGray
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { 
                                        searchQuery = ""
                                        viewModel.managerSearchQuery.value = ""
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear Search",
                                        tint = DuoGray,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                // CEFR Level Selector Title
                Text(
                    text = "SELECT LEVEL",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = DuoGray,
                    letterSpacing = 1.sp
                )
                
                // CEFR Level Selector Buttons Row - Horizontally Scrollable!
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(levelRowScrollState),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val levels = listOf("ALL", "A1", "A2", "B1", "B2", "C1")
                    levels.forEach { level ->
                        val count = levelCounts[level] ?: 0
                        val isSelected = selectedLevel == level
                        val levelColor = when (level) {
                            "ALL" -> Color(0xFF8A2BE2) // Violet for ALL
                            "A1" -> DuoGreen
                            "A2" -> DuoBlue
                            "B1" -> DuoOrange
                            "B2" -> DuoYellow
                            else -> DuoRed
                        }
                        
                        Box(
                            modifier = Modifier
                                .width(72.dp)
                                .height(46.dp)
                                .shadow(
                                    if (isSelected) 0.dp else 2.dp,
                                    RoundedCornerShape(12.dp)
                                )
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) levelColor else (if (isDark) DuoDarkCard else DuoSoftGray)
                                )
                                .clickable {
                                    selectedLevel = level
                                }
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) levelColor.copy(alpha = 0.5f) else (if (isDark) DuoDarkBorder else DuoLightGray),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .testTag("level_btn_$level"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = level,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp,
                                    color = if (isSelected) Color.White else (if (isDark) DuoDarkText else DuoSlate)
                                )
                                Text(
                                    text = "($count)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp,
                                    color = if (isSelected) Color.White.copy(alpha = 0.85f) else DuoGray
                                )
                            }
                        }
                    }
                }
                
                // Animated Visibility of Category Selection (No longer need selectedLevel != null check as selectedLevel starts with ALL!)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(
                        color = if (isDark) DuoDarkBorder.copy(alpha = 0.5f) else DuoLightGray.copy(alpha = 0.5f),
                        thickness = 1.dp,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    
                    // Category Selector Title
                    Text(
                        text = "SELECT CATEGORY",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = DuoGray,
                        letterSpacing = 1.sp
                    )
                    
                    // Category Selector Buttons Row - Horizontally Scrollable!
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(categoryRowScrollState),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val categories = listOf(
                            Triple("ALL", "🌐 ALL", "ALL"),
                            Triple("Noun", "🍎 Noun", "Noun"),
                            Triple("Verb", "🏃‍♂️ Verb", "Verb"),
                            Triple("Adjective", "✨ Adj", "Adj"),
                            Triple("Others", "🏷️ Others", "Others")
                        )
                        
                        categories.forEach { triple ->
                            val catKey = triple.first
                            val fullLabel = triple.second
                            val shortLabel = triple.third
                            val count = categoryCounts[catKey] ?: 0
                            val isSelected = selectedCategory == catKey
                            Box(
                                modifier = Modifier
                                    .width(96.dp)
                                    .height(44.dp)
                                    .shadow(
                                        if (isSelected) 0.dp else 1.dp,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isSelected) DuoBlue else (if (isDark) DuoDarkSurface else DuoSoftGray)
                                    )
                                    .clickable {
                                        selectedCategory = catKey
                                        selectedTopic = "ALL"
                                    }
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) DuoBlueDark else (if (isDark) DuoDarkBorder else DuoLightGray),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .testTag("category_btn_$catKey"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = fullLabel,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp,
                                        color = if (isSelected) Color.White else (if (isDark) DuoDarkText.copy(alpha = 0.8f) else DuoSlate),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "($count)",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        color = if (isSelected) Color.White.copy(alpha = 0.85f) else DuoGray
                                    )
                                }
                            }
                        }
                    }
                }

                // Horizontal scrollable topics row
                val topicRowScrollState = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(topicRowScrollState)
                        .padding(top = 4.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Topics:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = DuoGray,
                        modifier = Modifier.padding(end = 4.dp)
                    )

                    allTopics.forEach { topic ->
                        val isSelected = selectedTopic == topic
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSelected) DuoOrange.copy(alpha = 0.2f) 
                                    else (if (isDark) DuoDarkSurface else DuoSoftGray)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) DuoOrange else (if (isDark) DuoDarkBorder else DuoLightGray),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { selectedTopic = topic }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = when (topic) {
                                    "ALL" -> "🌐 All"
                                    "Akk", "Dat", "Ref", "Gen", "Akk+Dat", "Trennbar", "Irregular" -> topic
                                    else -> "# $topic"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (isSelected) DuoOrangeDark else (if (isDark) DuoDarkText else DuoSlate),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        
        HorizontalDivider(color = if (isDark) DuoDarkBorder else DuoLightGray, thickness = 1.dp)
        
        // Active Vocabulary Cards Display List
        Box(
            modifier = Modifier
                .weight(1f)
                .background(if (isDark) DuoDarkBg else DuoNaturalBg)
        ) {
            val searchResults = searchResultsByFolder
            if (searchResults != null) {
                // If search query is active, display smooth grouped folder results
                val confused = searchResults["confused"] ?: emptyList()
                val due = searchResults["due"] ?: emptyList()
                val mastered = searchResults["mastered"] ?: emptyList()
                val allMatches = searchResults["all"] ?: emptyList()
                
                val hasAnyMatches = confused.isNotEmpty() || due.isNotEmpty() || mastered.isNotEmpty() || allMatches.isNotEmpty()
                
                if (!hasAnyMatches) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("🔍", fontSize = 48.sp)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No words found!",
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            color = if (isDark) Color.White else DuoSlate
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "No vocabulary items matched \"$searchQuery\" in the current filtered category.",
                            textAlign = TextAlign.Center,
                            fontSize = 11.sp,
                            color = DuoGray,
                            lineHeight = 16.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 10.dp, bottom = 40.dp, start = 12.dp, end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // 1. Confused Words folder Group
                        if (confused.isNotEmpty()) {
                            item {
                                SearchSectionHeader(
                                    title = "Confused Words Folder",
                                    emoji = "🤔",
                                    count = confused.size,
                                    color = DuoRed,
                                    isDark = isDark
                                )
                            }
                            items(
                                items = confused,
                                key = { "confused_${it.id}" },
                                contentType = { "vocab_item" }
                            ) { vocab ->
                                val memberships = remember(vocab, allThemas, allVocabThemaLinks) {
                                    SmartDuplicateEngine.resolveActiveThemaMemberships(vocab, allThemas, allVocabThemaLinks)
                                }
                                VocabularyCompactItemCard(
                                    vocab = vocab,
                                    isDark = isDark,
                                    themaMemberships = memberships,
                                    onEdit = {
                                        vocabToEdit = vocab
                                        isEditModalOpen = true
                                    },
                                    onDelete = {
                                        vocabToDelete = vocab
                                        isDeleteConfirmOpen = true
                                    }
                                )
                            }
                        }

                        // 2. Revision Due folder Group
                        if (due.isNotEmpty()) {
                            item {
                                SearchSectionHeader(
                                    title = "Revision Due Folder",
                                    emoji = "⏰",
                                    count = due.size,
                                    color = DuoOrange,
                                    isDark = isDark
                                )
                            }
                            items(
                                items = due,
                                key = { "due_${it.id}" },
                                contentType = { "vocab_item" }
                            ) { vocab ->
                                val memberships = remember(vocab, allThemas, allVocabThemaLinks) {
                                    SmartDuplicateEngine.resolveActiveThemaMemberships(vocab, allThemas, allVocabThemaLinks)
                                }
                                VocabularyCompactItemCard(
                                    vocab = vocab,
                                    isDark = isDark,
                                    themaMemberships = memberships,
                                    onEdit = {
                                        vocabToEdit = vocab
                                        isEditModalOpen = true
                                    },
                                    onDelete = {
                                        vocabToDelete = vocab
                                        isDeleteConfirmOpen = true
                                    }
                                )
                            }
                        }

                        // 3. Revision Mastered folder Group
                        if (mastered.isNotEmpty()) {
                            item {
                                SearchSectionHeader(
                                    title = "Revision Mastered Folder",
                                    emoji = "🎓",
                                    count = mastered.size,
                                    color = DuoGreen,
                                    isDark = isDark
                                )
                            }
                            items(
                                items = mastered,
                                key = { "mastered_${it.id}" },
                                contentType = { "vocab_item" }
                            ) { vocab ->
                                val memberships = remember(vocab, allThemas, allVocabThemaLinks) {
                                    SmartDuplicateEngine.resolveActiveThemaMemberships(vocab, allThemas, allVocabThemaLinks)
                                }
                                VocabularyCompactItemCard(
                                    vocab = vocab,
                                    isDark = isDark,
                                    themaMemberships = memberships,
                                    onEdit = {
                                        vocabToEdit = vocab
                                        isEditModalOpen = true
                                    },
                                    onDelete = {
                                        vocabToDelete = vocab
                                        isDeleteConfirmOpen = true
                                    }
                                )
                            }
                        }

                        // 4. Vocabulary Manager folder group (All Matching)
                        if (allMatches.isNotEmpty()) {
                            item {
                                SearchSectionHeader(
                                    title = "Vocabulary Manager Folder",
                                    emoji = "📙",
                                    count = allMatches.size,
                                    color = DuoBlue,
                                    isDark = isDark
                                )
                            }
                            items(
                                items = allMatches,
                                key = { "all_${it.id}" },
                                contentType = { "vocab_item" }
                            ) { vocab ->
                                val memberships = remember(vocab, allThemas, allVocabThemaLinks) {
                                    SmartDuplicateEngine.resolveActiveThemaMemberships(vocab, allThemas, allVocabThemaLinks)
                                }
                                VocabularyCompactItemCard(
                                    vocab = vocab,
                                    isDark = isDark,
                                    themaMemberships = memberships,
                                    onEdit = {
                                        vocabToEdit = vocab
                                        isEditModalOpen = true
                                    },
                                    onDelete = {
                                        vocabToDelete = vocab
                                        isDeleteConfirmOpen = true
                                    }
                                )
                            }
                        }

                        // 5. Archived folder Group
                        val archived = searchResults["archived"] ?: emptyList()
                        if (archived.isNotEmpty()) {
                            item {
                                SearchSectionHeader(
                                    title = "Archived Folder (Done Set)",
                                    emoji = "📦",
                                    count = archived.size,
                                    color = Color(0xFF8A2BE2),
                                    isDark = isDark
                                )
                            }
                            items(
                                items = archived,
                                key = { "archived_${it.id}" },
                                contentType = { "vocab_item" }
                            ) { vocab ->
                                val memberships = remember(vocab, allThemas, allVocabThemaLinks) {
                                    SmartDuplicateEngine.resolveActiveThemaMemberships(vocab, allThemas, allVocabThemaLinks)
                                }
                                VocabularyCompactItemCard(
                                    vocab = vocab,
                                    isDark = isDark,
                                    themaMemberships = memberships,
                                    onEdit = {
                                        vocabToEdit = vocab
                                        isEditModalOpen = true
                                    },
                                    onDelete = {
                                        vocabToDelete = vocab
                                        isDeleteConfirmOpen = true
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                // If search query is blank, display selected filters normally
                if (selectedLevel == null) {
                    // State when no level is selected
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("💡", fontSize = 48.sp)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Explore Vocabulary",
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp,
                            color = if (isDark) Color.White else DuoSlate
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Click any CEFR level button above to view matching vocabulary category selections.",
                            textAlign = TextAlign.Center,
                            fontSize = 11.sp,
                            color = DuoGray,
                            lineHeight = 16.sp
                        )
                    }
                } else if (activeFilteredList.isEmpty()) {
                    // Empty state for this level + category combo
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("🦉", fontSize = 56.sp)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No words found!",
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            color = if (isDark) Color.White else DuoSlate
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "There are currently no words under Level $selectedLevel of category \"$selectedCategory\". You can import or add new items using the import utility tab.",
                            textAlign = TextAlign.Center,
                            fontSize = 11.sp,
                            color = DuoGray,
                            lineHeight = 16.sp
                        )
                    }
                } else {
                    // Fast-scrolling container with compact, interactive, expandable cards
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 10.dp, bottom = 40.dp, start = 12.dp, end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = activeFilteredList,
                            key = { "normal_${it.id}" },
                            contentType = { "vocab_item" }
                        ) { vocab ->
                            val memberships = remember(vocab, allThemas, allVocabThemaLinks) {
                                SmartDuplicateEngine.resolveActiveThemaMemberships(vocab, allThemas, allVocabThemaLinks)
                            }
                            VocabularyCompactItemCard(
                                vocab = vocab,
                                isDark = isDark,
                                themaMemberships = memberships,
                                onEdit = {
                                    vocabToEdit = vocab
                                    isEditModalOpen = true
                                },
                                onDelete = {
                                    vocabToDelete = vocab
                                    isDeleteConfirmOpen = true
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Modern Floating Search Overlay (Samsung Finder / Spotify / Play Store search UX style)
    AnimatedVisibility(
        visible = isSearchActive,
        enter = fadeIn(animationSpec = tween(250)) + slideInVertically(
            initialOffsetY = { -40 },
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
        ),
        exit = fadeOut(animationSpec = tween(200)) + slideOutVertically(
            targetOffsetY = { -40 },
            animationSpec = tween(200)
        )
    ) {
        FloatingSearchOverlay(
            isDark = isDark,
            searchQuery = searchQuery,
            onSearchQueryChange = {
                searchQuery = it
                viewModel.managerSearchQuery.value = it
            },
            searchResultsByFolder = searchResultsByFolder,
            onDismiss = { isSearchActive = false },
            onVocabClick = { vocab ->
                selectedVocabForDetail = vocab
            },
            onEdit = { vocab ->
                vocabToEdit = vocab
                isEditModalOpen = true
            },
            onDelete = { vocab ->
                vocabToDelete = vocab
                isDeleteConfirmOpen = true
            }
        )
    }
}

    // ----------------------------------------------------
    // POPUPS & DIALOGS
    // ----------------------------------------------------
    
    // 0. VOCABULARY DETAIL DIALOG
    if (selectedVocabForDetail != null) {
        VocabularyDetailDialog(
            vocab = selectedVocabForDetail!!,
            isDark = isDark,
            onDismiss = { selectedVocabForDetail = null },
            onEdit = {
                val vocab = selectedVocabForDetail!!
                selectedVocabForDetail = null
                vocabToEdit = vocab
                isEditModalOpen = true
            },
            onDelete = {
                val vocab = selectedVocabForDetail!!
                selectedVocabForDetail = null
                vocabToDelete = vocab
                isDeleteConfirmOpen = true
            },
            onSpeak = { text ->
                viewModel.speakGerman(text)
            }
        )
    }
    
    // 1. DELETE CONFIRMATION DIALOG
    if (isDeleteConfirmOpen && vocabToDelete != null) {
        val wordName = vocabToDelete!!.word
        AlertDialog(
            onDismissRequest = { isDeleteConfirmOpen = false; vocabToDelete = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray,
            modifier = Modifier.dialogFadeScale().testTag("delete_confirmation_dialog"),
            icon = {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(DuoRed.copy(alpha = 0.15f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = "Trash Icon", tint = DuoRed, modifier = Modifier.size(28.dp))
                }
            },
            title = {
                Text(
                    text = "Löschen?",
                    fontWeight = FontWeight.Black,
                    fontSize = 20.sp,
                    color = if (isDark) Color.White else DuoSlate
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to permanently delete \"$wordName\"? This action will also automatically synchronize immediately across simulated Firestore cloud services.",
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = if (isDark) DuoDarkText.copy(alpha = 0.8f) else DuoSlate
                )
            },
            dismissButton = {
                Button(
                    onClick = { isDeleteConfirmOpen = false; vocabToDelete = null },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDark) DuoDarkSurface else DuoLightGray,
                        contentColor = if (isDark) DuoDarkText else DuoSlate
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("KEEP WORD", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            },
            confirmButton = {
                DuoButton(
                    onClick = {
                        val word = vocabToDelete
                        if (word != null) {
                            viewModel.deleteVocabularyWord(word)
                        }
                        isDeleteConfirmOpen = false
                        vocabToDelete = null
                    },
                    backgroundColor = DuoRed,
                    shadowColor = DuoRedDark,
                    modifier = Modifier.width(110.dp)
                ) {
                    Text("DELETE", fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
            }
        )
    }
    
    // 2. EDIT MODAL DIALOG
    if (isEditModalOpen && vocabToEdit != null) {
        EditVocabularyModal(
            vocab = vocabToEdit!!,
            onDismiss = { isEditModalOpen = false; vocabToEdit = null },
            onSave = { updatedVocab ->
                viewModel.updateVocabularyWord(updatedVocab)
                isEditModalOpen = false
                vocabToEdit = null
            },
            isDark = isDark
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VocabularyCompactItemCard(
    vocab: VocabularyEntity,
    isDark: Boolean,
    themaMemberships: List<ThemaMembershipInfo> = emptyList(),
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }
    
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) DuoDarkCard else PaletteLilacMist
        ),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(
            1.dp,
            if (isDark) DuoDarkBorder else Color(0x1F000000)
        ),
        modifier = Modifier
            .animateItemAppearance(key = "vocab_compact_${vocab.id}")
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(24.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .cardPressScaleEffect()
            .clickable { isExpanded = !isExpanded }
            .animateContentSize()
    ) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {
            // Compact Header Row: Word & Bilingual Meanings stacked correctly
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Word and Article
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1.2f)
                ) {
                    Text(
                        text = vocab.word,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isDark) Color.White else DuoSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    
                    if (vocab.article.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = when (vocab.article.lowercase()) {
                                "der" -> DuoBlue.copy(alpha = 0.15f)
                                "die" -> DuoRed.copy(alpha = 0.15f)
                                else -> DuoGreen.copy(alpha = 0.15f)
                            },
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = vocab.article.uppercase(),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Black,
                                color = when (vocab.article.lowercase()) {
                                    "der" -> DuoBlue
                                    "die" -> DuoRedDark
                                    else -> DuoGreenDark
                                },
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                
                // Bilingual Meanings Row and Toggle Chevron side by side
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        Text(
                            text = vocab.englishMeaning,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) DuoDarkText.copy(alpha = 0.9f) else DuoSlate,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = vocab.banglaMeaning,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = DuoOrangeDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    
                    // Tiny Expand IconButton on each card
                    IconButton(
                        onClick = { isExpanded = !isExpanded },
                        modifier = Modifier.size(28.dp).testTag("expand_toggle_btn_${vocab.id}")
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isExpanded) "Collapse Card" else "Expand Card",
                            tint = DuoGreen,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            
            // Expanded Section containing Plural/Perfekt, Example Sentence, Topic, Edit/Delete
            if (isExpanded) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(
                    color = if (isDark) DuoDarkBorder else DuoLightGray,
                    thickness = 1.dp
                )
                Spacer(modifier = Modifier.height(8.dp))
                
                // Show Plural or Perfekt Form
                val hasPlural = vocab.partOfSpeech.equals("Noun", ignoreCase = true) && vocab.pluralForm.isNotEmpty()
                val hasPerfekt = vocab.partOfSpeech.equals("Verb", ignoreCase = true) && vocab.perfektForm.isNotEmpty()
                
                if (hasPlural || hasPerfekt) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = if (hasPlural) "Plural: " else "Perfekt: ",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = DuoGray
                        )
                        Text(
                            text = if (hasPlural) vocab.pluralForm else vocab.perfektForm,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = DuoGreen,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
                
                // Topic & Thema Tags
                if (vocab.topic.isNotEmpty() || themaMemberships.isNotEmpty() || vocab.themaName.isNotBlank()) {
                    FlowRow(
                        modifier = Modifier.padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (vocab.topic.isNotEmpty()) {
                            Text(
                                text = "Topic: ",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = DuoGray
                            )
                            Surface(
                                color = if (isDark) DuoDarkSurface else DuoSoftGray,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = vocab.topic,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) DuoDarkText else DuoSlate,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (themaMemberships.isNotEmpty()) {
                            themaMemberships.forEach { membership ->
                                Surface(
                                    color = DuoBlue.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "${membership.cefrLevel} • Thema ${com.example.data.database.formatSerialNumber(membership.themaNumber)}: ${membership.themaName}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        color = DuoBlueDark,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        } else if (vocab.themaName.isNotBlank() && vocab.themaNumber > 0) {
                            Surface(
                                color = DuoBlue.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "${vocab.cefrLevel} • Thema ${com.example.data.database.formatSerialNumber(vocab.themaNumber)}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = DuoBlueDark,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
                
                // Example Sentence & Translation
                if (vocab.exampleSentence.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isDark) DuoDarkSurface else DuoSoftGray,
                                RoundedCornerShape(10.dp)
                            )
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "EXAMPLE SENTENCE",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            color = DuoGray
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = vocab.exampleSentence,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) DuoDarkText else DuoSlate,
                            lineHeight = 16.sp
                        )
                        if (vocab.exampleTranslation.isNotEmpty()) {
                            Text(
                                text = vocab.exampleTranslation,
                                fontSize = 11.sp,
                                color = DuoGray,
                                lineHeight = 15.sp,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
                
                // Action Buttons for current word
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Edit button
                    Button(
                        onClick = onEdit,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDark) DuoDarkSurface else DuoBlueLight,
                            contentColor = DuoBlueDark
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .border(
                                1.dp,
                                if (isDark) DuoDarkBorder else DuoBlue.copy(alpha = 0.3f),
                                RoundedCornerShape(10.dp)
                            )
                            .testTag("card_edit_btn_${vocab.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Word Card",
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("EDIT", fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                    
                    Spacer(modifier = Modifier.width(8.dp))
                    
                    // Delete button
                    Button(
                        onClick = onDelete,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDark) DuoDarkSurface else DuoRedLight,
                            contentColor = DuoRedDark
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .border(
                                1.dp,
                                if (isDark) DuoDarkBorder else DuoRed.copy(alpha = 0.3f),
                                RoundedCornerShape(10.dp)
                            )
                            .testTag("card_delete_btn_${vocab.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Word Card",
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("DELETE", fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditVocabularyModal(
    vocab: VocabularyEntity,
    onDismiss: () -> Unit,
    onSave: (VocabularyEntity) -> Unit,
    isDark: Boolean
) {
    // Retain inputs locally
    var inputWord by remember { mutableStateOf(vocab.word) }
    var inputPos by remember { mutableStateOf(vocab.partOfSpeech) }
    var inputPlural by remember { mutableStateOf(vocab.pluralForm) }
    var inputPerfekt by remember { mutableStateOf(vocab.perfektForm) }
    var inputEnglish by remember { mutableStateOf(vocab.englishMeaning) }
    var inputBangla by remember { mutableStateOf(vocab.banglaMeaning) }
    var inputTopic by remember { mutableStateOf(vocab.topic) }
    var inputLevel by remember { mutableStateOf(vocab.cefrLevel) }
    var inputExampleWord by remember { mutableStateOf(vocab.exampleSentence) }
    var inputExampleTrans by remember { mutableStateOf(vocab.exampleTranslation) }
    
    // Auto Article extraction
    var inputArticle by remember { mutableStateOf(vocab.article) }
    var inputPraeteritum by remember { mutableStateOf(vocab.praeteritumForm) }
    var inputComparative by remember { mutableStateOf(vocab.comparativeForm) }
    var inputSuperlative by remember { mutableStateOf(vocab.superlativeForm) }
    
    // Simple state change triggers
    LaunchedEffect(inputWord, inputPos) {
        if (inputPos.equals("Noun", ignoreCase = true)) {
            val lower = inputWord.lowercase().trim()
            if (inputArticle.isEmpty()) {
                if (lower.startsWith("der ")) inputArticle = "der"
                else if (lower.startsWith("die ")) inputArticle = "die"
                else if (lower.startsWith("das ")) inputArticle = "das"
            }
        } else {
            inputArticle = ""
        }
    }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = if (isDark) DuoDarkCard else DuoSoftGray,
        modifier = Modifier
            .fillMaxWidth()
            .dialogFadeScale()
            .testTag("edit_vocab_dialog_modal"),
        title = {
            Text(
                text = "Edit Vocabulary Card",
                fontWeight = FontWeight.Black,
                fontSize = 18.sp,
                color = if (isDark) Color.White else DuoSlate
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Word Field
                Text("GERMAN WORD *", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGreenDark)
                OutlinedTextField(
                    value = inputWord,
                    onValueChange = { inputWord = it },
                    singleLine = true,
                    placeholder = { Text("e.g. der Tisch / laufen") },
                    colors = editFieldColors(isDark),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("edit_word_input")
                )
                
                // CEFR Level Row
                Text("CEFR LEVEL", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val levels = listOf("A1", "A2", "B1", "B2", "C1")
                    levels.forEach { level ->
                        val isSelected = inputLevel.uppercase() == level
                        Button(
                            onClick = { inputLevel = level },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSelected) DuoGreen else (if (isDark) DuoDarkSurface else DuoSoftGray),
                                contentColor = if (isSelected) Color.White else (if (isDark) DuoDarkText else DuoSlate)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .border(1.dp, if (isSelected) DuoGreenDark else (if (isDark) DuoDarkBorder else DuoLightGray), RoundedCornerShape(8.dp)),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(level, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                
                // Part of Speech Selection Row
                Text("PART OF SPEECH (POS)", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val poses = listOf("Noun", "Verb", "Adjective", "Other")
                    poses.forEach { pos ->
                        val isSelected = inputPos.equals(pos, ignoreCase = true)
                        Button(
                            onClick = { inputPos = pos },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSelected) DuoBlue else (if (isDark) DuoDarkSurface else DuoSoftGray),
                                contentColor = if (isSelected) Color.White else (if (isDark) DuoDarkText else DuoSlate)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .border(1.dp, if (isSelected) DuoBlueDark else (if (isDark) DuoDarkBorder else DuoLightGray), RoundedCornerShape(8.dp)),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(pos, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                
                // Extra forms (Plural for Nouns, Perfekt for Verbs)
                AnimatedVisibility(visible = inputPos.equals("Noun", ignoreCase = true)) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("ARTICLE", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                        OutlinedTextField(
                            value = inputArticle,
                            onValueChange = { inputArticle = it },
                            singleLine = true,
                            placeholder = { Text("e.g. der / die / das") },
                            colors = editFieldColors(isDark),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("edit_article_input")
                        )

                        Text("PLURAL FORM", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                        OutlinedTextField(
                            value = inputPlural,
                            onValueChange = { inputPlural = it },
                            singleLine = true,
                            placeholder = { Text("e.g. die Tische") },
                            colors = editFieldColors(isDark),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("edit_plural_input")
                        )
                    }
                }
                AnimatedVisibility(visible = inputPos.equals("Verb", ignoreCase = true)) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("PRÄTERITUM FORM", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                        OutlinedTextField(
                            value = inputPraeteritum,
                            onValueChange = { inputPraeteritum = it },
                            singleLine = true,
                            placeholder = { Text("e.g. ging / machte") },
                            colors = editFieldColors(isDark),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("edit_praeteritum_input")
                        )

                        Text("PERFEKT FORM (ist/hat gegangenen)", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                        OutlinedTextField(
                            value = inputPerfekt,
                            onValueChange = { inputPerfekt = it },
                            singleLine = true,
                            placeholder = { Text("e.g. ist gelaufen") },
                            colors = editFieldColors(isDark),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("edit_perfekt_input")
                        )
                    }
                }
                AnimatedVisibility(visible = inputPos.equals("Adjective", ignoreCase = true)) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("COMPARATIVE FORM", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                        OutlinedTextField(
                            value = inputComparative,
                            onValueChange = { inputComparative = it },
                            singleLine = true,
                            placeholder = { Text("e.g. besser / wärmer") },
                            colors = editFieldColors(isDark),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("edit_comparative_input")
                        )

                        Text("SUPERLATIVE FORM", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                        OutlinedTextField(
                            value = inputSuperlative,
                            onValueChange = { inputSuperlative = it },
                            singleLine = true,
                            placeholder = { Text("e.g. am besten / am wärmsten") },
                            colors = editFieldColors(isDark),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("edit_superlative_input")
                        )
                    }
                }
                
                // English Meaning
                Text("ENGLISH MEANING *", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                OutlinedTextField(
                    value = inputEnglish,
                    onValueChange = { inputEnglish = it },
                    singleLine = true,
                    placeholder = { Text("e.g. the table") },
                    colors = editFieldColors(isDark),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("edit_english_input")
                )
                
                // Bangla Meaning
                Text("BANGLA MEANING *", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                OutlinedTextField(
                    value = inputBangla,
                    onValueChange = { inputBangla = it },
                    singleLine = true,
                    placeholder = { Text("e.g. টেবিল") },
                    colors = editFieldColors(isDark),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("edit_bangla_input")
                )
                
                // Topic
                Text("TOPIC/TAG", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                OutlinedTextField(
                    value = inputTopic,
                    onValueChange = { inputTopic = it },
                    singleLine = true,
                    placeholder = { Text("e.g. Furniture / Household") },
                    colors = editFieldColors(isDark),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("edit_topic_input")
                )
                
                // Example sentence
                Text("GERMAN EXAMPLE", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                OutlinedTextField(
                    value = inputExampleWord,
                    onValueChange = { inputExampleWord = it },
                    singleLine = false,
                    maxLines = 2,
                    placeholder = { Text("e.g. Der Tisch ist alt.") },
                    colors = editFieldColors(isDark),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("edit_example_input")
                )
                
                // Example translation
                Text("EXAMPLE TRANSLATION", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                OutlinedTextField(
                    value = inputExampleTrans,
                    onValueChange = { inputExampleTrans = it },
                    singleLine = false,
                    maxLines = 2,
                    placeholder = { Text("e.g. The table is old.") },
                    colors = editFieldColors(isDark),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("edit_example_trans_input")
                )
            }
        },
        dismissButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDark) DuoDarkSurface else DuoLightGray,
                    contentColor = if (isDark) DuoDarkText else DuoSlate
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("edit_cancel_btn")
            ) {
                Text("CANCEL", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        },
        confirmButton = {
            DuoButton(
                onClick = {
                    if (inputWord.trim().isEmpty() || inputEnglish.trim().isEmpty() || inputBangla.trim().isEmpty()) {
                        return@DuoButton
                    }
                    
                    val levelCode = when (inputLevel.uppercase()) {
                        "A1" -> 1
                        "A2" -> 2
                        "B1" -> 3
                        "B2" -> 4
                        "C1" -> 5
                        else -> 1
                    }
                    
                    val updatedVocab = vocab.copy(
                        word = inputWord.trim(),
                        partOfSpeech = inputPos.trim().replaceFirstChar { it.uppercase() },
                        pluralForm = if (inputPos.equals("Noun", ignoreCase = true)) inputPlural.trim() else "",
                        perfektForm = if (inputPos.equals("Verb", ignoreCase = true)) inputPerfekt.trim() else "",
                        praeteritumForm = if (inputPos.equals("Verb", ignoreCase = true)) inputPraeteritum.trim() else "",
                        comparativeForm = if (inputPos.equals("Adjective", ignoreCase = true)) inputComparative.trim() else "",
                        superlativeForm = if (inputPos.equals("Adjective", ignoreCase = true)) inputSuperlative.trim() else "",
                        englishMeaning = inputEnglish.trim(),
                        banglaMeaning = inputBangla.trim(),
                        topic = inputTopic.trim().ifEmpty { "General" },
                        cefrLevel = inputLevel.uppercase(),
                        levelCode = levelCode,
                        article = if (inputPos.equals("Noun", ignoreCase = true)) inputArticle.trim() else "",
                        exampleSentence = inputExampleWord.trim(),
                        exampleTranslation = inputExampleTrans.trim()
                    )
                    onSave(updatedVocab)
                },
                backgroundColor = DuoGreen,
                shadowColor = DuoGreenDark,
                modifier = Modifier.width(130.dp).testTag("edit_save_btn")
            ) {
                Text("SAVE PROGRESS", fontWeight = FontWeight.Black, fontSize = 12.sp)
            }
        }
    )
}

@Composable
fun editFieldColors(isDark: Boolean): TextFieldColors {
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = if (isDark) DuoDarkText else DuoSlate,
        unfocusedTextColor = if (isDark) DuoDarkText else DuoSlate,
        focusedContainerColor = if (isDark) DuoDarkBg else DuoSoftGray,
        unfocusedContainerColor = if (isDark) DuoDarkBg else DuoSoftGray,
        focusedBorderColor = DuoGreen,
        unfocusedBorderColor = if (isDark) DuoDarkBorder else DuoLightGray
    )
}

@Composable
fun SearchSectionHeader(
    title: String,
    emoji: String,
    count: Int,
    color: Color,
    isDark: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 20.sp)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                color = if (isDark) Color.White else DuoSlate
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(color)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = "$count ITEMS",
                color = Color.White,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FloatingSearchOverlay(
    isDark: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    searchResultsByFolder: Map<String, List<VocabularyEntity>>?,
    onDismiss: () -> Unit,
    onVocabClick: (VocabularyEntity) -> Unit,
    onEdit: (VocabularyEntity) -> Unit,
    onDelete: (VocabularyEntity) -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    
    // Auto-focus search textfield as soon as dedicated screen overlay mounts
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
    
    // Dimmed transparent background layer (Requirement 1: dim or blur background slightly)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onDismiss() }
    ) {
        // Floating search panel container mimicking Samsung Finder / Spotify / Play Store search UI (Requirement 5)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding() // Keyboard-safe layout: auto-scroll results above keyboard (Requirement 4)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { /* prevent click propagation to backdrop */ }
            ) {
                Spacer(modifier = Modifier.height(12.dp))
                // Top float panel for search entry
                Surface(
                    color = if (isDark) DuoDarkSurface else PaletteAstroBound,
                    tonalElevation = 8.dp,
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(1.5.dp, if (isDark) DuoGreen.copy(alpha = 0.5f) else PaletteDeepSage),
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(16.dp, RoundedCornerShape(28.dp))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        // Back Icon (Dismiss)
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Close Search Mode",
                                tint = DuoGreen,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        
                        // Large Focused Search Field
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = {
                                Text(
                                    text = "Type German, English, Topic...",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DuoGray
                                )
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                                unfocusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                cursorColor = DuoGreen
                            ),
                            singleLine = true,
                            textStyle = LocalTextStyle.current.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Search
                            ),
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { onSearchQueryChange("") },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear text",
                                            tint = DuoGray,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focusRequester)
                                .testTag("vocabulary_search_field_active")
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(14.dp))
                
                // Result statistics banner
                if (searchQuery.isNotBlank() && searchResultsByFolder != null) {
                    val count = (searchResultsByFolder["confused"]?.size ?: 0) +
                                (searchResultsByFolder["due"]?.size ?: 0) +
                                (searchResultsByFolder["mastered"]?.size ?: 0) +
                                (searchResultsByFolder["all"]?.size ?: 0) +
                                (searchResultsByFolder["archived"]?.size ?: 0)
                                
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SEARCH RESULTS FOR \"$searchQuery\"",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isDark) DuoDarkText.copy(alpha = 0.6f) else DuoGray,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "$count found",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = DuoGreen
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                
                // Live interactive search list
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (isDark) DuoDarkBg.copy(alpha = 0.95f) else DuoSoftGray)
                        .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(24.dp))
                        .padding(horizontal = 12.dp)
                ) {
                    if (searchQuery.isBlank()) {
                        // Helpful blank tip state
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("⚡", fontSize = 48.sp)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Start Typing to Search",
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp,
                                color = if (isDark) Color.White else DuoSlate
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Search across vocabulary items, English translations, topic hashtags, and CEFR levels in real-time.",
                                textAlign = TextAlign.Center,
                                fontSize = 12.sp,
                                color = DuoGray,
                                lineHeight = 18.sp
                            )
                        }
                    } else if (searchResultsByFolder == null || 
                        ((searchResultsByFolder["confused"]?.isEmpty() ?: true) &&
                         (searchResultsByFolder["due"]?.isEmpty() ?: true) &&
                         (searchResultsByFolder["mastered"]?.isEmpty() ?: true) &&
                         (searchResultsByFolder["all"]?.isEmpty() ?: true) &&
                         (searchResultsByFolder["archived"]?.isEmpty() ?: true))
                    ) {
                        // Empty matched state
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("🦖", fontSize = 48.sp)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Keine passenden Wörter",
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp,
                                color = if (isDark) Color.White else DuoSlate
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "No vocabulary items matched \"$searchQuery\". Try searching another term or tag.",
                                textAlign = TextAlign.Center,
                                fontSize = 12.sp,
                                color = DuoGray,
                                lineHeight = 18.sp
                            )
                        }
                    } else {
                        val confused = searchResultsByFolder["confused"] ?: emptyList()
                        val due = searchResultsByFolder["due"] ?: emptyList()
                        val mastered = searchResultsByFolder["mastered"] ?: emptyList()
                        val allMatches = searchResultsByFolder["all"] ?: emptyList()
                        val archived = searchResultsByFolder["archived"] ?: emptyList()
                        
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 16.dp, bottom = 120.dp), // Extra bottom padding: Keep keyboard invisible safe (Requirement 4)
                            verticalArrangement = Arrangement.spacedBy(12.dp) // Generous card spacing (Requirement 2)
                        ) {
                            if (confused.isNotEmpty()) {
                                item {
                                    SearchSectionHeader(
                                        title = "Confused Folder",
                                        emoji = "🤔",
                                        count = confused.size,
                                        color = DuoRed,
                                        isDark = isDark
                                    )
                                }
                                items(
                                    items = confused,
                                    key = { "search_confused_${it.id}" },
                                    contentType = { "vocab_search_item" }
                                ) { vocab ->
                                    PremiumSearchResultCard(
                                        vocab = vocab,
                                        isDark = isDark,
                                        searchHighlight = searchQuery,
                                        onClick = { onVocabClick(vocab) },
                                        onEdit = { onEdit(vocab) },
                                        onDelete = { onDelete(vocab) }
                                    )
                                }
                            }
                            
                            if (due.isNotEmpty()) {
                                item {
                                    SearchSectionHeader(
                                        title = "Revision Due Folder",
                                        emoji = "⏰",
                                        count = due.size,
                                        color = DuoOrange,
                                        isDark = isDark
                                    )
                                }
                                items(
                                    items = due,
                                    key = { "search_due_${it.id}" },
                                    contentType = { "vocab_search_item" }
                                ) { vocab ->
                                    PremiumSearchResultCard(
                                        vocab = vocab,
                                        isDark = isDark,
                                        searchHighlight = searchQuery,
                                        onClick = { onVocabClick(vocab) },
                                        onEdit = { onEdit(vocab) },
                                        onDelete = { onDelete(vocab) }
                                    )
                                }
                            }
                            
                            if (mastered.isNotEmpty()) {
                                item {
                                    SearchSectionHeader(
                                        title = "Revision Mastered Folder",
                                        emoji = "🎓",
                                        count = mastered.size,
                                        color = DuoGreen,
                                        isDark = isDark
                                    )
                                }
                                items(
                                    items = mastered,
                                    key = { "search_mastered_${it.id}" },
                                    contentType = { "vocab_search_item" }
                                ) { vocab ->
                                    PremiumSearchResultCard(
                                        vocab = vocab,
                                        isDark = isDark,
                                        searchHighlight = searchQuery,
                                        onClick = { onVocabClick(vocab) },
                                        onEdit = { onEdit(vocab) },
                                        onDelete = { onDelete(vocab) }
                                    )
                                }
                            }
                            
                            if (allMatches.isNotEmpty()) {
                                item {
                                    SearchSectionHeader(
                                        title = "Vocabulary Manager Folder",
                                        emoji = "📙",
                                        count = allMatches.size,
                                        color = DuoBlue,
                                        isDark = isDark
                                    )
                                }
                                items(
                                    items = allMatches,
                                    key = { "search_all_${it.id}" },
                                    contentType = { "vocab_search_item" }
                                ) { vocab ->
                                    PremiumSearchResultCard(
                                        vocab = vocab,
                                        isDark = isDark,
                                        searchHighlight = searchQuery,
                                        onClick = { onVocabClick(vocab) },
                                        onEdit = { onEdit(vocab) },
                                        onDelete = { onDelete(vocab) }
                                    )
                                }
                            }

                            if (archived.isNotEmpty()) {
                                item {
                                    SearchSectionHeader(
                                        title = "Archived Folder (Done Set)",
                                        emoji = "📦",
                                        count = archived.size,
                                        color = Color(0xFF8A2BE2),
                                        isDark = isDark
                                    )
                                }
                                items(
                                    items = archived,
                                    key = { "search_archived_${it.id}" },
                                    contentType = { "vocab_search_item" }
                                ) { vocab ->
                                    PremiumSearchResultCard(
                                        vocab = vocab,
                                        isDark = isDark,
                                        searchHighlight = searchQuery,
                                        onClick = { onVocabClick(vocab) },
                                        onEdit = { onEdit(vocab) },
                                        onDelete = { onDelete(vocab) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PremiumSearchResultCard(
    vocab: VocabularyEntity,
    isDark: Boolean,
    searchHighlight: String,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    // Choose neon accent color based on CEFR level
    val cefrAccent = when (vocab.cefrLevel.uppercase()) {
        "A1" -> DuoGreen
        "A2" -> DuoBlue
        "B1" -> DuoOrange
        "B2" -> DuoYellow
        else -> DuoRed
    }
    
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) DuoDarkCard else PaletteAstroBound
        ),
        shape = RoundedCornerShape(26.dp), // Rich rounded corners
        border = BorderStroke(
            width = 1.dp,
            color = if (isDark) DuoDarkBorder.copy(alpha = 0.8f) else Color(0x1F000000)
        ),
        modifier = Modifier
            .animateItemAppearance(key = "search_result_${vocab.id}")
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(26.dp))
            .cardPressScaleEffect()
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(18.dp) // Generous spacing (Requirement 2)
        ) {
            // Main Top Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Word and Meta-Tags Column
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Larger and dynamic display target (Requirement 2)
                        Text(
                            text = vocab.word,
                            fontSize = 21.sp, // Enlarged German word (was 17.sp) - Requirement 2
                            fontWeight = FontWeight.Black,
                            color = if (isDark) Color.White else DuoSlate
                        )
                        
                        // Article Pill tag
                        if (vocab.article.isNotEmpty()) {
                            Surface(
                                color = when (vocab.article.lowercase()) {
                                    "der" -> DuoBlue.copy(alpha = 0.18f)
                                    "die" -> DuoRed.copy(alpha = 0.18f)
                                    else -> DuoGreen.copy(alpha = 0.18f)
                                },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = when (vocab.article.lowercase()) {
                                        "der" -> DuoBlue
                                        "die" -> DuoRed
                                        else -> DuoGreen
                                    }
                                )
                            ) {
                                Text(
                                    text = vocab.article.uppercase(),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = when (vocab.article.lowercase()) {
                                        "der" -> DuoBlue
                                        "die" -> DuoRedDark
                                        else -> DuoGreenDark
                                    },
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(6.dp))
                    
                    // CEFR tag + POS Tag Row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // CEFR Button / Tag
                        Box(
                            modifier = Modifier
                                .background(cefrAccent.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                .border(1.dp, cefrAccent.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = vocab.cefrLevel.uppercase(),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                color = cefrAccent
                            )
                        }
                        
                        // Part of speech Tag
                        Box(
                            modifier = Modifier
                                .background(if (isDark) DuoDarkSurface else DuoSoftGray, RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = vocab.partOfSpeech.uppercase(),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = DuoGray
                            )
                        }
                        
                        // Topic hashtag
                        if (vocab.topic.isNotEmpty() && !vocab.topic.equals("General", ignoreCase = true)) {
                            Text(
                                text = "#${vocab.topic}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = DuoOrangeDark
                            )
                        }
                    }
                }
                
                // Meaning side-column (Requirement 2: larger and clearer labels)
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Text(
                        text = vocab.englishMeaning,
                        fontSize = 14.sp, // Enlarged English meaning (Requirement 2)
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) DuoDarkText.copy(alpha = 0.95f) else DuoSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = vocab.banglaMeaning,
                        fontSize = 13.sp, // Enlarged Bangla meaning (Requirement 2)
                        fontWeight = FontWeight.Bold,
                        color = DuoOrangeDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                
                Spacer(modifier = Modifier.width(6.dp))
                
                // Info icon or Chevron pointing to detail action
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "View Details",
                    tint = cefrAccent,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VocabularyDetailDialog(
    vocab: VocabularyEntity,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSpeak: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = if (isDark) DuoDarkCard else DuoSoftGray,
        modifier = Modifier
            .fillMaxWidth()
            .dialogFadeScale()
            .padding(16.dp),
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Category Tag/Badge & CEFR Level Badge
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val cefrAccent = when (vocab.cefrLevel.uppercase()) {
                        "A1" -> DuoGreen
                        "A2" -> DuoBlue
                        "B1" -> DuoOrange
                        "B2" -> DuoYellow
                        else -> DuoRed
                    }
                    // CEFR Badge
                    Box(
                        modifier = Modifier
                            .background(cefrAccent.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                            .border(1.5.dp, cefrAccent.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = vocab.cefrLevel.uppercase(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = cefrAccent
                        )
                    }
                    // Part of Speech Badge
                    Box(
                        modifier = Modifier
                            .background(if (isDark) DuoDarkSurface else DuoSoftGray, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = vocab.partOfSpeech.uppercase(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = DuoGray
                        )
                    }
                    
                    // Topic tag
                    if (vocab.topic.isNotEmpty() && !vocab.topic.equals("General", ignoreCase = true)) {
                        Text(
                            text = "#${vocab.topic}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = DuoOrangeDark
                        )
                    }
                }
                
                // Close button
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close detail card",
                        tint = DuoGray,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Primary German word and Audio Speaker section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = vocab.word,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isDark) Color.White else DuoSlate,
                            lineHeight = 34.sp
                        )
                    }
                    
                    // Large speak button
                    IconButton(
                        onClick = { onSpeak(vocab.word) },
                        modifier = Modifier
                            .size(48.dp)
                            .background(DuoBlue.copy(alpha = 0.15f), CircleShape)
                            .border(1.5.dp, DuoBlue.copy(alpha = 0.4f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VolumeUp,
                            contentDescription = "Speak word in German",
                            tint = DuoBlue,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                HorizontalDivider(color = if (isDark) DuoDarkBorder else DuoLightGray, thickness = 1.dp)

                // Bilingual translations (English and Bangla)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isDark) DuoDarkSurface else DuoSoftGray,
                            RoundedCornerShape(12.dp)
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "English: ",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = DuoGray,
                            modifier = Modifier.width(60.dp)
                        )
                        Text(
                            text = vocab.englishMeaning,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isDark) DuoDarkText else DuoSlate
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Bangla: ",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = DuoGray,
                            modifier = Modifier.width(60.dp)
                        )
                        Text(
                            text = vocab.banglaMeaning,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            color = DuoOrangeDark
                        )
                    }
                }

                // Dynamic detail views per part of speech
                when (vocab.partOfSpeech.lowercase()) {
                    "noun" -> {
                        val nounInfo = NounHelper.getNounInfo(vocab)
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "NOUN FIELDS",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = DuoGray,
                                letterSpacing = 0.5.sp
                            )
                            DetailFieldRow(
                                label = "Article", 
                                value = nounInfo.article.uppercase().ifEmpty { "N/A" },
                                isDark = isDark,
                                valueColor = if (isDark) nounInfo.genderColorDark else nounInfo.genderColorLight
                            )
                            DetailFieldRow(
                                label = "Plural Form", 
                                value = nounInfo.pluralForm.ifEmpty { "N/A" },
                                isDark = isDark,
                                onPlay = if (nounInfo.pluralForm.isNotEmpty()) { { onSpeak(nounInfo.pluralForm) } } else null
                            )
                            DetailFieldRow(
                                label = "Plural Pattern", 
                                value = nounInfo.pluralPattern.ifEmpty { "N/A" },
                                isDark = isDark
                            )
                        }
                    }
                    "verb" -> {
                        val verbInfo = VerbHelper.getVerbInfo(vocab)
                        val grammarNote = GrammarNotesSystem.getGrammarNote(vocab)
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "VERB FIELDS",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = DuoGray,
                                letterSpacing = 0.5.sp
                            )
                            DetailFieldRow(
                                label = "Infinitive", 
                                value = verbInfo.infinitive.ifEmpty { "N/A" },
                                isDark = isDark,
                                onPlay = if (verbInfo.infinitive.isNotEmpty()) { { onSpeak(verbInfo.infinitive) } } else null
                            )
                            DetailFieldRow(
                                label = "Präteritum", 
                                value = verbInfo.praeteritum.ifEmpty { "N/A" },
                                isDark = isDark,
                                onPlay = if (verbInfo.praeteritum.isNotEmpty()) { { onSpeak(verbInfo.praeteritum) } } else null
                            )
                            DetailFieldRow(
                                label = "Perfekt", 
                                value = verbInfo.perfekt.ifEmpty { "N/A" },
                                isDark = isDark,
                                onPlay = if (verbInfo.perfekt.isNotEmpty()) { { onSpeak(verbInfo.perfekt) } } else null
                            )
                            if (grammarNote != null) {
                                DetailFieldRow(
                                    label = "Grammar Note", 
                                    value = grammarNote.structure.ifEmpty { "N/A" },
                                    isDark = isDark,
                                    valueColor = if (grammarNote.case == "Akk") Color(0xFFFF4B4B) else Color(0xFF1CB0F6)
                                )
                                DetailFieldRow(
                                    label = "Case Helper", 
                                    value = "${grammarNote.case} (${grammarNote.localizedHint})",
                                    isDark = isDark
                                )
                            }
                        }
                    }
                    "adjective" -> {
                        val adjInfo = AdjectiveHelper.getAdjectiveInfo(vocab)
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "ADJECTIVE FIELDS",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = DuoGray,
                                letterSpacing = 0.5.sp
                            )
                            DetailFieldRow(
                                label = "Positive", 
                                value = adjInfo.positive.ifEmpty { "N/A" },
                                isDark = isDark,
                                onPlay = if (adjInfo.positive.isNotEmpty()) { { onSpeak(adjInfo.positive) } } else null
                            )
                            DetailFieldRow(
                                label = "Comparative", 
                                value = adjInfo.comparative.ifEmpty { "N/A" },
                                isDark = isDark,
                                onPlay = if (adjInfo.comparative.isNotEmpty()) { { onSpeak(adjInfo.comparative) } } else null
                            )
                            DetailFieldRow(
                                label = "Superlative", 
                                value = adjInfo.superlative.ifEmpty { "N/A" },
                                isDark = isDark,
                                onPlay = if (adjInfo.superlative.isNotEmpty()) { { onSpeak(adjInfo.superlative) } } else null
                            )
                        }
                    }
                    else -> {
                        // Other POS types
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "ADDITIONAL METADATA",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = DuoGray,
                                letterSpacing = 0.5.sp
                            )
                            vocab.grammarForm.takeIf { it.isNotEmpty() }?.let { form ->
                                DetailFieldRow(label = "Grammar Form", value = form, isDark = isDark)
                            }
                            DetailFieldRow(label = "Easy Streak", value = "${vocab.easyStreak} reviews", isDark = isDark)
                            val status = if (vocab.isLearned) "Learned 🎓" else "Learning ✏️"
                            DetailFieldRow(label = "Progress", value = status, isDark = isDark)
                        }
                    }
                }

                // German Example Sentence & Translation
                if (vocab.exampleSentence.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isDark) DuoDarkSurface else DuoSoftGray,
                                RoundedCornerShape(12.dp)
                            )
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "GERMAN EXAMPLE SENTENCE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = DuoGray,
                                letterSpacing = 0.5.sp
                            )
                            IconButton(
                                onClick = { onSpeak(vocab.exampleSentence) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VolumeUp,
                                    contentDescription = "Speak example sentence",
                                    tint = DuoBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = vocab.exampleSentence,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) DuoDarkText else DuoSlate,
                            lineHeight = 18.sp
                        )
                        if (vocab.exampleTranslation.isNotEmpty()) {
                            Text(
                                text = vocab.exampleTranslation,
                                fontSize = 12.sp,
                                color = DuoGray,
                                lineHeight = 16.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Edit Button
                Button(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDark) DuoDarkSurface else DuoBlueLight,
                        contentColor = DuoBlueDark
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp) // Large touch target!
                        .border(
                            1.dp,
                            if (isDark) DuoDarkBorder else DuoBlue.copy(alpha = 0.4f),
                            RoundedCornerShape(12.dp)
                        )
                        .testTag("detail_dialog_edit_btn_${vocab.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit word",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("EDIT", fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp)
                }

                // Delete Button
                Button(
                    onClick = onDelete,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDark) DuoDarkSurface else DuoRedLight,
                        contentColor = DuoRedDark
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp) // Large touch target!
                        .border(
                            1.dp,
                            if (isDark) DuoDarkBorder else DuoRed.copy(alpha = 0.4f),
                            RoundedCornerShape(12.dp)
                        )
                        .testTag("detail_dialog_delete_btn_${vocab.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete word",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("DELETE", fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp)
                }
            }
        }
    )
}

@Composable
fun DetailFieldRow(
    label: String,
    value: String,
    isDark: Boolean,
    valueColor: Color? = null,
    onPlay: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isDark) DuoDarkBorder.copy(alpha = 0.5f) else DuoLightGray,
                RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = label,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = DuoGray
            )
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                color = valueColor ?: (if (isDark) DuoDarkText else DuoSlate)
            )
        }
        
        if (onPlay != null) {
            IconButton(
                onClick = onPlay,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.VolumeUp,
                    contentDescription = "Speak $value",
                    tint = DuoBlue,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
