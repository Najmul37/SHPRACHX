package com.example.view

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import com.example.ui.theme.LocalThemeIsDark
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.launch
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel
import com.example.data.database.VocabularyEntity
import com.example.data.database.normalizeGermanWord
import com.example.data.database.PracticeSessionState
import androidx.compose.ui.graphics.graphicsLayer

data class NounSessionItem(
    val noun: VocabularyEntity,
    val mode: String
)

data class UndoHistoryState(
    val index: Int,
    val correctCount: Int,
    val wrongAnswerQueueList: List<Int>,
    val activeSessionItems: List<NounSessionItem>,
    val word: VocabularyEntity,
    val userStats: com.example.data.database.UserStatsEntity,
    val dailyActivity: com.example.data.database.DailyActivityEntity?,
    val timestamp: Long
)

@Composable
fun PracticeScreen(
    viewModel: GermanLingoViewModel,
    type: String,
    modifier: Modifier = Modifier
) {
    if (type.equals("Verb", ignoreCase = true)) {
        VerbPracticeScreen(viewModel = viewModel, modifier = modifier)
        return
    }

    if (type.equals("Adjective", ignoreCase = true)) {
        AdjectivePracticeScreen(viewModel = viewModel, modifier = modifier)
        return
    }

    val isDark = LocalThemeIsDark.current
    val allVocab by viewModel.allVocabulary.collectAsState()
    val dateFormatter = remember { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()) }

    // Grab only ARCHIVED (Learned) nouns from the system
    val practiceNouns by remember {
        derivedStateOf {
            allVocab.filter {
                it.isArchived && !it.isDeleted && it.partOfSpeech.equals("Noun", ignoreCase = true)
            }
        }
    }

    // Level Filter State
    var selectedLevel by remember { mutableStateOf("ALL") }
    var selectedSrsFilter by remember { mutableStateOf("ALL") }

    // Filtered by selected level and SRS filters
    val filteredNounsByLevel by remember {
        derivedStateOf {
            val lvlFiltered = if (selectedLevel == "ALL") {
                practiceNouns
            } else {
                practiceNouns.filter { it.cefrLevel.equals(selectedLevel, ignoreCase = true) }
            }
            val now = System.currentTimeMillis()
            when (selectedSrsFilter) {
                "DUE" -> {
                    lvlFiltered.filter {
                        val next = it.nextReview ?: it.nextReviewTimestamp
                        next <= now
                    }
                }
                "WEAK" -> {
                    lvlFiltered.filter {
                        val strength = it.memoryStrength ?: 0.0
                        strength <= 2.0
                    }
                }
                "STABLE" -> {
                    lvlFiltered.filter {
                        val strength = it.memoryStrength ?: 0.0
                        strength > 2.0
                    }
                }
                "NEW_LEARNED" -> {
                    lvlFiltered.filter {
                        val state = it.srsState ?: "learning"
                        state == "learning" || it.lastReviewedAt == null || it.lastReviewedAt == 0L
                    }
                }
                else -> lvlFiltered
            }
        }
    }

    // Practice UI/Session States
    var practiceState by remember { mutableStateOf("MODE_SELECTION") } // "MODE_SELECTION", "ACTIVE_SESSION", "SUMMARY"
    var selectedMode by remember { mutableStateOf("ARTICLE") } // "ARTICLE", "MEANING", "TYPED"
    var isShuffleMode by remember { mutableStateOf(false) }

    // Active session datasets
    var activeSessionItems by remember { mutableStateOf<List<NounSessionItem>>(emptyList()) }
    var currentIndex by remember { mutableStateOf(0) }
    var correctCount by remember { mutableStateOf(0) }

    // Smart Adaptive memory metrics
    val wrongAnswerQueue = remember { mutableStateListOf<Int>() }
    var isDifficultReview by remember { mutableStateOf(false) }
    var selectedLimitSize by remember { mutableStateOf("30") }
    var originalSessionCount by remember { mutableStateOf(0) }

    var undoState by remember { mutableStateOf<UndoHistoryState?>(null) }

    LaunchedEffect(undoState) {
        if (undoState != null) {
            kotlinx.coroutines.delay(4000)
            undoState = null
        }
    }

    // Resume/Reset triggers
    var showResumeOption by remember { mutableStateOf(false) }
    var savedSessionStateByVM by remember { mutableStateOf<PracticeSessionState?>(null) }

    fun saveSessionState() {
        if (viewModel.isCustomFilteringActive) return
        if (practiceState == "ACTIVE_SESSION" && activeSessionItems.isNotEmpty()) {
            val wordIds = activeSessionItems.map { it.noun.id }
            val state = PracticeSessionState(
                category = "Noun",
                level = selectedLevel,
                mode = selectedMode,
                isShuffle = isShuffleMode,
                wordIds = wordIds,
                currentIndex = currentIndex,
                correctCount = correctCount,
                wrongIds = wrongAnswerQueue.toList(),
                originalCount = originalSessionCount,
                limitSize = selectedLimitSize
            )
            viewModel.savePracticeSession("Noun", selectedMode, state)
        }
    }

    fun resumeSession(state: PracticeSessionState) {
        selectedLevel = state.level
        selectedMode = state.mode
        isShuffleMode = state.isShuffle
        selectedLimitSize = state.limitSize ?: "30"
        originalSessionCount = state.originalCount ?: state.wordIds.size

        val idToVocab = practiceNouns.associateBy { it.id }
        val items = state.wordIds.mapNotNull { id -> idToVocab[id] }
        if (items.isNotEmpty()) {
            activeSessionItems = items.map { NounSessionItem(it, state.mode) }
            currentIndex = state.currentIndex
            correctCount = state.correctCount
            wrongAnswerQueue.clear()
            state.wrongIds?.let { wrongAnswerQueue.addAll(it) }
            practiceState = "ACTIVE_SESSION"
        } else {
            viewModel.clearPracticeSession("Noun", state.mode)
        }
        showResumeOption = false
    }

    fun resetSession() {
        val mode = savedSessionStateByVM?.mode ?: "MEANING"
        viewModel.clearPracticeSession("Noun", mode)
        showResumeOption = false
        practiceState = "MODE_SELECTION"
    }

    fun initSession(mode: String, shuffle: Boolean) {
        selectedMode = mode
        isShuffleMode = shuffle
        isDifficultReview = false
        wrongAnswerQueue.clear()

        val isCustom = viewModel.isCustomFilteringActive

        // 1. Filter by level or exact custom set range
        var filtered = if (isCustom) {
            (viewModel.customFilteredWords ?: emptyList()).filter { !it.isDeleted && it.isArchived }
        } else {
            if (selectedLevel == "ALL") {
                practiceNouns
            } else {
                practiceNouns.filter { it.cefrLevel.equals(selectedLevel, ignoreCase = true) }
            }
        }
        
        // Apply SRS filter safely (only for standard practice, not custom set ranges)
        if (!isCustom) {
            val now = System.currentTimeMillis()
            filtered = when (selectedSrsFilter) {
                "DUE" -> {
                    filtered.filter {
                        val next = it.nextReview ?: it.nextReviewTimestamp
                        next <= now
                    }
                }
                "WEAK" -> {
                    filtered.filter {
                        val strength = it.memoryStrength ?: 0.0
                        strength <= 2.0
                    }
                }
                "STABLE" -> {
                    filtered.filter {
                        val strength = it.memoryStrength ?: 0.0
                        strength > 2.0
                    }
                }
                "NEW_LEARNED" -> {
                    filtered.filter {
                        val state = it.srsState ?: "learning"
                        state == "learning" || it.lastReviewedAt == null || it.lastReviewedAt == 0L
                    }
                }
                else -> filtered
            }
        }
        
        // 2. Filter by mode requirements to isolate datasets
        filtered = when (mode) {
            "ARTICLE" -> {
                filtered.filter { 
                    val art = it.article.lowercase().trim()
                    art == "der" || art == "die" || art == "das"
                }
            }
            "MEANING" -> {
                filtered.filter { it.englishMeaning.isNotBlank() || it.banglaMeaning.isNotBlank() }
            }
            "TYPED" -> {
                filtered.filter { it.word.isNotBlank() }
            }
            else -> filtered
        }

        // 3. Smart Adaptive Prioritization ranking (preserve exact serial order in custom range mode)
        val prioritized = if (isCustom) {
            filtered
        } else {
            filtered.sortedWith(
                compareBy<VocabularyEntity> { !it.isConfused } // Confused ones first
                    .thenBy {
                        when (it.difficultyRating) {
                            "confused" -> 0
                            "hard" -> 1
                            "medium" -> 2
                            "" -> 3
                            "easy" -> 4
                            else -> 3
                        }
                    }
                    .thenBy { it.lastLearnedTimestamp }
            )
        }

        // 4. Session Sizing slice (never truncate custom set ranges)
        val limited = if (isCustom || selectedLimitSize == "ALL") {
            prioritized
        } else {
            prioritized.take(selectedLimitSize.toIntOrNull() ?: 30)
        }
        
        // 5. Smart Shuffle inside slice if selected
        val finalOrderedList = if (shuffle) limited.shuffled() else limited
        
        // 6. Map to Session items with isolated mode (each mode uses ONLY its own layout/type)
        activeSessionItems = finalOrderedList.map { noun ->
            NounSessionItem(noun, mode)
        }
        originalSessionCount = activeSessionItems.size
        currentIndex = 0
        correctCount = 0
        practiceState = "ACTIVE_SESSION"

        saveSessionState()
    }

    fun handleModeSelection(mode: String) {
        if (viewModel.isCustomFilteringActive) {
            initSession(mode, isShuffleMode)
            return
        }
        val saved = viewModel.loadPracticeSession("Noun", mode)
        if (saved != null && saved.wordIds.isNotEmpty() && saved.currentIndex < saved.wordIds.size) {
            savedSessionStateByVM = saved
            showResumeOption = true
        } else {
            initSession(mode, isShuffleMode)
        }
    }

    Scaffold(
        containerColor = if (isDark) DuoDarkBg else DuoNaturalBg,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (practiceState == "ACTIVE_SESSION") {
                            practiceState = "MODE_SELECTION"
                        } else {
                            viewModel.setScreen("practice")
                        }
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (isDark) DuoDarkCard else DuoSoftGray)
                        .border(
                            width = 1.dp,
                            color = if (isDark) DuoDarkBorder else DuoLightGray,
                            shape = CircleShape
                        )
                        .testTag("practice_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Navigate back",
                        tint = if (isDark) Color.White else DuoSlate
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = if (practiceState == "ACTIVE_SESSION") "Noun Training Session" else "Noun Practice Room",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isDark) DuoDarkText else DuoSlate
                    )
                    if (practiceState != "ACTIVE_SESSION") {
                        Text(
                            text = "Recall and lock in your learned German nouns",
                            fontSize = 12.sp,
                            color = DuoGray,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                AnimatedVisibility(
                    visible = practiceState == "ACTIVE_SESSION" && undoState != null,
                    enter = fadeIn() + expandHorizontally(),
                    exit = fadeOut() + shrinkHorizontally()
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(DuoOrange.copy(alpha = 0.15f))
                            .border(1.5.dp, DuoOrange.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                            .clickable {
                                undoState?.let { state ->
                                    viewModel.revertDatabaseState(state.word, state.userStats, state.dailyActivity)
                                    currentIndex = state.index
                                    correctCount = state.correctCount
                                    wrongAnswerQueue.clear()
                                    wrongAnswerQueue.addAll(state.wrongAnswerQueueList)
                                    activeSessionItems = state.activeSessionItems
                                    undoState = null
                                    saveSessionState()
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("undo_button"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Undo,
                            contentDescription = "Undo",
                            tint = DuoOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Undo",
                            color = DuoOrange,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            val saved = savedSessionStateByVM
            if (showResumeOption && saved != null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    ResumePracticeCard(
                        category = "Noun",
                        level = saved.level,
                        mode = saved.mode,
                        itemCount = saved.wordIds.size,
                        currentIndex = saved.currentIndex,
                        onResume = { resumeSession(saved) },
                        onReset = { resetSession() },
                        isDark = isDark
                    )
                }
            } else {
                when (practiceState) {
                    "MODE_SELECTION" -> {
                        ModeSelectionScreen(
                            viewModel = viewModel,
                            learnedNounCount = filteredNounsByLevel.size,
                            selectedLevel = selectedLevel,
                            onLevelChange = { selectedLevel = it },
                            selectedSrsFilter = selectedSrsFilter,
                            onSrsFilterChange = { selectedSrsFilter = it },
                            isShuffleMode = isShuffleMode,
                            onShuffleChange = { isShuffleMode = it },
                            onStartMode = { mode -> handleModeSelection(mode) },
                            isDark = isDark,
                            selectedSize = selectedLimitSize,
                            onSizeSelected = { selectedLimitSize = it }
                        )
                    }
                    "ACTIVE_SESSION" -> {
                        if (currentIndex < activeSessionItems.size) {
                            val sessionItem = activeSessionItems[currentIndex]
                            val resolvedNoun = allVocab.find { it.id == sessionItem.noun.id } ?: sessionItem.noun
                            ActivePracticeSession(
                                noun = resolvedNoun,
                                mode = sessionItem.mode,
                                currentIndex = currentIndex,
                                totalCount = activeSessionItems.size,
                                correctCount = correctCount,
                                onCorrectAnswer = { wasCorrect ->
                                    val todayStrStr = dateFormatter.format(java.util.Calendar.getInstance().time)
                                    val currentStats = viewModel.userStats.value
                                    val currentActivity = viewModel.allDailyActivity.value.find { it.date == todayStrStr }
                                    undoState = UndoHistoryState(
                                        index = currentIndex,
                                        correctCount = correctCount,
                                        wrongAnswerQueueList = wrongAnswerQueue.toList(),
                                        activeSessionItems = activeSessionItems.toList(),
                                        word = resolvedNoun,
                                        userStats = currentStats,
                                        dailyActivity = currentActivity,
                                        timestamp = System.currentTimeMillis()
                                    )

                                    if (wasCorrect) {
                                        viewModel.playSound("correct")
                                        correctCount++
                                    } else {
                                        viewModel.playSound("wrong")
                                        // WRONG ANSWER REPEAT SYSTEM:
                                        // Add item to wrong answer queue if not already there
                                        if (!wrongAnswerQueue.contains(resolvedNoun.id)) {
                                            wrongAnswerQueue.add(resolvedNoun.id)
                                        }

                                        // Reinsert the hard card 4 positions later (meaning it appears as the 5th card)
                                        val mutableItems = activeSessionItems.toMutableList()
                                        val targetIndex = minOf(currentIndex + 4, mutableItems.size)
                                        if (targetIndex > currentIndex) {
                                            mutableItems.add(targetIndex, sessionItem)
                                            activeSessionItems = mutableItems
                                        }
                                    }
                                    viewModel.recordPracticeRating(resolvedNoun, if (wasCorrect) "easy" else "confused")
                                    saveSessionState()
                                },
                                onNext = {
                                    currentIndex++
                                    viewModel.logSessionProgress(
                                        screenName = "NounPractice",
                                        currentIndex = currentIndex,
                                        sessionSize = activeSessionItems.size,
                                        wrongQueueSize = wrongAnswerQueue.size
                                    )
                                    if (currentIndex >= activeSessionItems.size) {
                                        viewModel.clearPracticeSession("Noun", selectedMode)
                                        practiceState = "SUMMARY"
                                    } else {
                                        saveSessionState()
                                    }
                                },
                                isDark = isDark,
                                onSpeak = { viewModel.speakGerman(it) }
                            )
                        } else {
                            viewModel.clearPracticeSession("Noun", selectedMode)
                            practiceState = "SUMMARY"
                        }
                    }
                    "SUMMARY" -> {
                        val hasMistakes = wrongAnswerQueue.isNotEmpty()
                        PracticeSummaryScreen(
                            totalQuestions = originalSessionCount,
                            correctCount = correctCount,
                            modeTitle = when (selectedMode) {
                                "ARTICLE" -> "Article Practice"
                                "MEANING" -> "Meaning Recall"
                                else -> "Typed Recall"
                            },
                            onRestart = {
                                initSession(selectedMode, isShuffleMode)
                            },
                            onBackToSelection = {
                                practiceState = "MODE_SELECTION"
                            },
                            onBackHome = {
                                viewModel.setScreen("practice")
                            },
                            isDark = isDark,
                            onReviewDifficult = if (hasMistakes) {
                                {
                                    val idToVocab = practiceNouns.associateBy { it.id }
                                    val difficultItems = wrongAnswerQueue.mapNotNull { idToVocab[it] }
                                    if (difficultItems.isNotEmpty()) {
                                        activeSessionItems = difficultItems.map { NounSessionItem(it, selectedMode) }
                                        originalSessionCount = activeSessionItems.size
                                        currentIndex = 0
                                        correctCount = 0
                                        wrongAnswerQueue.clear()
                                        isDifficultReview = true
                                        practiceState = "ACTIVE_SESSION"
                                        saveSessionState()
                                    }
                                }
                            } else null
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ModeSelectionScreen(
    viewModel: GermanLingoViewModel,
    learnedNounCount: Int,
    selectedLevel: String,
    onLevelChange: (String) -> Unit,
    selectedSrsFilter: String,
    onSrsFilterChange: (String) -> Unit,
    isShuffleMode: Boolean,
    onShuffleChange: (Boolean) -> Unit,
    onStartMode: (String) -> Unit,
    isDark: Boolean,
    selectedSize: String,
    onSizeSelected: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (viewModel.isCustomFilteringActive) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = DuoGreen.copy(alpha = 0.15f)
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(2.dp, DuoGreen, RoundedCornerShape(24.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "⚡ SMART PRACTICE FILTER LOADED",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = DuoGreen,
                            letterSpacing = 1.sp
                        )
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear smart filter",
                            tint = DuoGreen,
                            modifier = Modifier
                                .size(24.dp)
                                .clickable { viewModel.clearCustomPracticeFilters() }
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Level: ${viewModel.customLevel} • Category: ${viewModel.customCategory} • Set: ${viewModel.customSetNumber} • Range: ${viewModel.customRangeText}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) Color.White else DuoSlate
                    )
                    Text(
                        text = "Practicing ${viewModel.customFilteredWords?.size ?: 0} selected words. To configure a new custom practice, return to the Recall Practice Hub.",
                        fontSize = 11.sp,
                        color = DuoGray
                    )
                }
            }
        }

        // Noun Library Summary Alert Board
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (isDark) DuoDarkCard else DuoSoftGray
            ),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .shadow(elevation = 2.dp, shape = RoundedCornerShape(20.dp))
                .border(2.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(20.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .background(DuoBlue.copy(alpha = 0.15f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("🏷️", fontSize = 26.sp)
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = "Learned Noun Storage",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) DuoDarkText else DuoSlate
                    )
                    Text(
                        text = if (viewModel.isCustomFilteringActive) {
                            "${viewModel.customFilteredWords?.size ?: 0} customized practice words ready"
                        } else if (selectedLevel == "ALL") {
                            "$learnedNounCount fully mastered nouns available"
                        } else {
                            "$learnedNounCount mastered nouns in Level $selectedLevel"
                        },
                        fontSize = 13.sp,
                        color = DuoBlueDark,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Level Filter System!
        LevelSelector(
            selectedLevel = selectedLevel,
            onLevelSelected = onLevelChange,
            isDark = isDark
        )

        // SRS Filter System!
        SrsFilterSelector(
            selectedFilter = selectedSrsFilter,
            onFilterSelected = onSrsFilterChange,
            isDark = isDark
        )

        // Session Size Filter System!
        SessionSizeSelector(
            selectedSize = selectedSize,
            onSizeSelected = onSizeSelected,
            isDark = isDark
        )

        val effectiveNounCount = if (viewModel.isCustomFilteringActive) {
            viewModel.customFilteredWords?.size ?: 0
        } else {
            learnedNounCount
        }
        if (effectiveNounCount == 0) {
            // Emptiness view
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text("📭", fontSize = 64.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Practice is Empty",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isDark) DuoDarkText else DuoSlate
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "To unlock noun practice sessions, study new nouns from your vocabulary decks first, and move them to \"Learned\" by selecting \"Not Again\" in the memory card tool!",
                        fontSize = 13.sp,
                        color = DuoGray,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                }
            }
            return
        }

        // Global controls row: Shuffle Mode Mode
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (isDark) DuoDarkCard else DuoSoftGray
            ),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .shadow(elevation = 1.dp, shape = RoundedCornerShape(24.dp))
                .border(2.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(24.dp))
                .clickable { onShuffleChange(!isShuffleMode) }
                .testTag("shuffle_mode_row")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Shuffle",
                        tint = if (isShuffleMode) DuoGreen else DuoGray,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Shuffle Mode",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) DuoDarkText else DuoSlate
                        )
                        Text(
                            text = "Randomize sequence of practicing cards",
                            fontSize = 11.sp,
                            color = DuoGray
                        )
                    }
                }
                Switch(
                    checked = isShuffleMode,
                    onCheckedChange = { onShuffleChange(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = DuoGreen,
                        uncheckedThumbColor = DuoGray,
                        uncheckedTrackColor = if (isDark) DuoDarkBorder else DuoLightGray
                    ),
                    modifier = Modifier.testTag("shuffle_switch")
                )
            }
        }

        Text(
            text = "CHOOSE PRACTICE TYPE",
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            color = DuoGray,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(top = 8.dp)
        )

        // Practice Mode 1: Article Practice
        ModeSelectionCard(
            title = "1. Article Practice",
            desc = "Master the core German genders. Test der, die, das of nouns precisely.",
            emoji = "🎭",
            accentColor = DuoBlue,
            onClick = { onStartMode("ARTICLE") },
            isDark = isDark,
            testTag = "mode_card_article"
        )

        // Practice Mode 2: Meaning Recall
        ModeSelectionCard(
            title = "2. Meaning Recall",
            desc = "Flashcard self-assessment training to test English/Bangla definitions.",
            emoji = "💭",
            accentColor = DuoOrange,
            onClick = { onStartMode("MEANING") },
            isDark = isDark,
            testTag = "mode_card_meaning"
        )

        // Practice Mode 3: Typed Recall
        ModeSelectionCard(
            title = "3. Typed Recall",
            desc = "Spell out absolute noun forms with flexible correction helpers.",
            emoji = "⌨️",
            accentColor = DuoYellowDark,
            onClick = { onStartMode("TYPED") },
            isDark = isDark,
            testTag = "mode_card_typed"
        )
    }
}

@Composable
fun ModeSelectionCard(
    title: String,
    desc: String,
    emoji: String,
    accentColor: Color,
    onClick: () -> Unit,
    isDark: Boolean,
    testTag: String
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray
        ),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(elevation = 2.dp, shape = RoundedCornerShape(24.dp))
            .border(2.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(24.dp))
            .cardPressScaleEffect()
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(accentColor.copy(alpha = 0.15f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(emoji, fontSize = 22.sp)
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) DuoDarkText else DuoSlate
                )
                Text(
                    text = desc,
                    fontSize = 12.sp,
                    color = DuoGray,
                    lineHeight = 16.sp
                )
            }
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Start",
                tint = accentColor,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun ColumnScope.ActivePracticeSession(
    noun: VocabularyEntity,
    mode: String,
    currentIndex: Int,
    totalCount: Int,
    correctCount: Int,
    onCorrectAnswer: (Boolean) -> Unit,
    onNext: () -> Unit,
    isDark: Boolean,
    onSpeak: (String) -> Unit
) {
    val progressPercent = if (totalCount > 0) (currentIndex + 1).toFloat() / totalCount.toFloat() else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Flat Progress Indicator Board
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Card ${currentIndex + 1} of $totalCount",
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                color = DuoGray
            )

            Text(
                text = "Score: $correctCount correct",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = DuoGreen
            )
        }

        LinearProgressIndicator(
            progress = { progressPercent },
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape),
            color = DuoGreen,
            trackColor = if (isDark) DuoDarkBorder else DuoLightGray
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Card Container employing unique Composition Local key-resets on index changes
        key(currentIndex) {
            when (mode) {
                "ARTICLE" -> {
                    ArticlePracticeCard(
                        noun = noun,
                        onCorrectAnswer = onCorrectAnswer,
                        onNext = onNext,
                        isDark = isDark,
                        modifier = Modifier.weight(1f)
                    )
                }
                "MEANING" -> {
                    MeaningRecallCard(
                        noun = noun,
                        onCorrectAnswer = onCorrectAnswer,
                        onNext = onNext,
                        isDark = isDark,
                        onSpeak = onSpeak,
                        modifier = Modifier.weight(1f)
                    )
                }
                "TYPED" -> {
                    TypedRecallCard(
                        noun = noun,
                        onCorrectAnswer = onCorrectAnswer,
                        onNext = onNext,
                        isDark = isDark,
                        onSpeak = onSpeak,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun ArticlePracticeCard(
    noun: VocabularyEntity,
    onCorrectAnswer: (Boolean) -> Unit,
    onNext: () -> Unit,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    var selectedArticle by remember { mutableStateOf<String?>(null) }
    val correctArticle = remember(noun) { noun.article.lowercase().trim() }
    val nounWord = remember(noun) { normalizeGermanWord(noun.word) }

    val hasAnswered = selectedArticle != null
    val isAnswerCorrect = selectedArticle == correctArticle

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray
        ),
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 4.dp, shape = RoundedCornerShape(24.dp))
            .border(2.5.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(24.dp))
            .testTag("article_practice_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Front top section
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 16.dp)
            ) {
                Text(
                    text = "SELECT CORRECT ARTICLE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = DuoGray,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(28.dp))

                // e.g. ___ Buch
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (hasAnswered) {
                        Text(
                            text = correctArticle,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isAnswerCorrect) DuoGreen else DuoRed,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    } else {
                        Text(
                            text = "___",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Black,
                            color = DuoGray,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }

                    Text(
                        text = nounWord,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isDark) DuoDarkText else DuoSlate
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Quick clue mappings
                Text(
                    text = "${noun.englishMeaning} | ${noun.banglaMeaning}",
                    fontSize = 14.sp,
                    color = DuoGray,
                    fontWeight = FontWeight.Normal,
                    textAlign = TextAlign.Center
                )

                if (noun.pluralForm.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Plural Form: ${noun.pluralForm}",
                        fontSize = 12.sp,
                        color = DuoBlueDark,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Interactive response block
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!hasAnswered) {
                    // Choices row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("der", "die", "das").forEach { articleChoice ->
                            Button(
                                onClick = {
                                    selectedArticle = articleChoice
                                    onCorrectAnswer(articleChoice == correctArticle)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = when (articleChoice) {
                                        "der" -> DuoBlue
                                        "die" -> DuoOrange
                                        else -> DuoYellowDark
                                    }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .shadow(2.dp, RoundedCornerShape(14.dp))
                                    .testTag("article_btn_$articleChoice")
                            ) {
                                Text(
                                    text = articleChoice.replaceFirstChar { it.uppercase() },
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                } else {
                    // Result feedback blocks
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                if (isAnswerCorrect) DuoGreen.copy(alpha = 0.15f)
                                else DuoRed.copy(alpha = 0.15f)
                            )
                            .border(
                                1.5.dp,
                                if (isAnswerCorrect) DuoGreen else DuoRed,
                                RoundedCornerShape(24.dp)
                            )
                            .padding(16.dp)
                    ) {
                        Icon(
                            imageVector = if (isAnswerCorrect) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = "Result Icon",
                            tint = if (isAnswerCorrect) DuoGreen else DuoRed,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (isAnswerCorrect) "Richtig! Excellent recall!" else "Falsch! Learning is key.",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = if (isAnswerCorrect) DuoGreenDark else DuoRedDark
                            )
                            Text(
                                text = "Correct answer is: $correctArticle $nounWord",
                                fontSize = 13.sp,
                                color = if (isDark) DuoDarkText else DuoSlate
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = onNext,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DuoGreen
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .shadow(3.dp, RoundedCornerShape(14.dp))
                            .testTag("btn_article_next")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "Next Card",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowRight,
                                contentDescription = "Next Icon",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MeaningRecallCard(
    noun: VocabularyEntity,
    onCorrectAnswer: (Boolean) -> Unit,
    onNext: () -> Unit,
    isDark: Boolean,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var isFlipped by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray
        ),
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 4.dp, shape = RoundedCornerShape(24.dp))
            .border(2.5.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(24.dp))
            .testTag("meaning_practice_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Text Indicator
            Text(
                text = if (!isFlipped) "MENTAL RECALL REVELATION" else "ANSWERS CONFIRMED",
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                color = DuoGray,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(top = 8.dp)
            )

            // Dynamic flip content panel
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = isFlipped,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(220))
                    },
                    label = "RevealAnimation"
                ) { flippedState ->
                    if (!flippedState) {
                        // FRONT SIDE of card template
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = noun.banglaMeaning,
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Black,
                                color = DuoGreen,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = noun.englishMeaning,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) DuoDarkText else DuoSlate,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        // BACK SIDE of card template (answers revealed)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                        ) {
                            val rawWord = "${noun.article} ${normalizeGermanWord(noun.word)}"
                            val wordLength = rawWord.length
                            val wordFontSize = if (wordLength > 20) 24.sp else if (wordLength > 14) 28.sp else 34.sp
                            val wordLineHeight = if (wordLength > 20) 28.sp else if (wordLength > 14) 34.sp else 40.sp

                            Text(
                                text = rawWord,
                                fontSize = wordFontSize,
                                lineHeight = wordLineHeight,
                                fontWeight = FontWeight.Black,
                                color = if (isDark) Color.White else DuoSlate,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (noun.pluralForm.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Plural: ${noun.pluralForm}",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) Color(0xFF93C5FD) else DuoBlueDark,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Audio Pronunciation Row BELOW the vocabulary text
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Button(
                                    onClick = { onSpeak("${noun.article} ${normalizeGermanWord(noun.word)}") },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = DuoBlue.copy(alpha = 0.12f),
                                        contentColor = DuoBlue
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.VolumeUp,
                                        contentDescription = "Speak Pronunciation",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Word", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }

                                if (noun.pluralForm.isNotEmpty()) {
                                    Button(
                                        onClick = { onSpeak(noun.pluralForm) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = DuoBlue.copy(alpha = 0.12f),
                                            contentColor = DuoBlue
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.VolumeUp,
                                            contentDescription = "Speak Plural",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Plural", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            if (noun.exampleSentence.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(20.dp))
                                Text(
                                    text = "Beispiel:",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DuoGray
                                )
                                Text(
                                    text = noun.exampleSentence,
                                    fontSize = 13.sp,
                                    color = DuoGray,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Controls bottom panel
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!isFlipped) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onCorrectAnswer(false)
                                onNext()
                            },
                            border = BorderStroke(2.dp, if (isDark) DuoDarkBorder else DuoGreen),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = if (isDark) Color.Transparent else Color(0x1F58CC02), contentColor = if (isDark) DuoGray else DuoGreen),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("skip_meaning_btn")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.SkipNext, contentDescription = "Skip", modifier = Modifier.size(20.dp), tint = DuoGray)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Skip", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }

                        Button(
                            onClick = { isFlipped = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DuoBlue
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.5f)
                                .height(52.dp)
                                .shadow(3.dp, RoundedCornerShape(14.dp))
                                .testTag("reveal_answer_btn")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = "Reveal Answer",
                                    tint = Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Reveal Answer",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = Color.White
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                onCorrectAnswer(false)
                                onNext()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DuoRed
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .shadow(2.dp, RoundedCornerShape(14.dp))
                                .testTag("self_grade_confused")
                        ) {
                            Text(
                                text = "Confused",
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }

                        Button(
                            onClick = {
                                onCorrectAnswer(true)
                                onNext()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DuoGreen
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .shadow(2.dp, RoundedCornerShape(14.dp))
                                .testTag("self_grade_easy")
                        ) {
                            Text(
                                text = "Got It!",
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TypedRecallCard(
    noun: VocabularyEntity,
    onCorrectAnswer: (Boolean) -> Unit,
    onNext: () -> Unit,
    isDark: Boolean,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var typedText by remember { mutableStateOf("") }
    var hasChecked by remember { mutableStateOf(false) }
    var isCorrect by remember { mutableStateOf(false) }

    val focusManager = LocalFocusManager.current
    val nounWord = remember(noun) { normalizeGermanWord(noun.word) }
    val correctArticle = remember(noun) { noun.article.lowercase().trim() }

    val shakeOffset = remember { Animatable(0f) }
    val successScale = remember { Animatable(1f) }
    val coroutineScope = rememberCoroutineScope()

    val checkAnswer = {
        if (typedText.trim().isNotEmpty() && !hasChecked) {
            focusManager.clearFocus()
            val correctResult = checkTypedAnswer(typedText, noun)
            isCorrect = correctResult
            onCorrectAnswer(correctResult)
            hasChecked = true

            if (correctResult) {
                coroutineScope.launch {
                    successScale.animateTo(1.1f, spring(dampingRatio = 0.4f, stiffness = 400f))
                    successScale.animateTo(1f, spring(dampingRatio = 0.8f))
                }
            } else {
                coroutineScope.launch {
                    shakeOffset.animateTo(-15f, tween(50))
                    shakeOffset.animateTo(15f, tween(50))
                    shakeOffset.animateTo(-10f, tween(50))
                    shakeOffset.animateTo(10f, tween(50))
                    shakeOffset.animateTo(-5f, tween(50))
                    shakeOffset.animateTo(5f, tween(50))
                    shakeOffset.animateTo(0f, tween(50))
                }
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray
        ),
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer(
                translationX = shakeOffset.value,
                scaleX = successScale.value,
                scaleY = successScale.value
            )
            .shadow(elevation = 4.dp, shape = RoundedCornerShape(24.dp))
            .border(2.5.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(24.dp))
            .testTag("typed_practice_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Front section
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "SPELL AND TRANSLATE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = DuoGray,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = noun.banglaMeaning,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    color = DuoBlueDark,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = noun.englishMeaning,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) DuoDarkText else DuoSlate,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                if (!hasChecked) {
                    OutlinedTextField(
                        value = typedText,
                        onValueChange = { typedText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("typed_input_field"),
                        placeholder = { Text("Type word with article...") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { checkAnswer() }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                            unfocusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                            focusedBorderColor = DuoBlue,
                            unfocusedBorderColor = if (isDark) DuoDarkBorder else DuoLightGray,
                            focusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray,
                            unfocusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )
                } else {
                    // Lock input and color based on correctness
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isCorrect) DuoGreen.copy(alpha = 0.15f) else DuoRed.copy(alpha = 0.15f))
                            .border(1.5.dp, if (isCorrect) DuoGreen else DuoRed, RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    ) {
                        Column {
                            Text(
                                text = "Your Input:",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = DuoGray
                            )
                            Text(
                                text = typedText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDark) DuoDarkText else DuoSlate
                            )
                        }
                    }
                }
            }

            // Results indicators
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (hasChecked) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(if (isCorrect) DuoGreen.copy(alpha = 0.12f) else DuoRed.copy(alpha = 0.12f))
                            .padding(12.dp)
                    ) {
                        Icon(
                            imageVector = if (isCorrect) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = "Accuracy Icon",
                            tint = if (isCorrect) DuoGreen else DuoRed,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (isCorrect) "Excellent! Richtig!" else "Let's review the spelling:",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = if (isCorrect) DuoGreenDark else DuoRedDark
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Correct: $correctArticle $nounWord" + if (noun.pluralForm.isNotEmpty()) " (Pl: ${noun.pluralForm})" else "",
                                    fontSize = 13.sp,
                                    color = if (isDark) DuoDarkText else DuoSlate
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    IconButton(
                                        onClick = { onSpeak("$correctArticle $nounWord") },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.VolumeUp,
                                            contentDescription = "Speak Word",
                                            tint = DuoBlue,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    if (noun.pluralForm.isNotEmpty()) {
                                        IconButton(
                                            onClick = { onSpeak(noun.pluralForm) },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.VolumeUp,
                                                contentDescription = "Speak Plural",
                                                tint = DuoBlue,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = onNext,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DuoGreen
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .shadow(3.dp, RoundedCornerShape(14.dp))
                            .testTag("btn_typed_next")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Next Card",
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowRight,
                                contentDescription = "Next icon",
                                tint = Color.White
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onCorrectAnswer(false)
                                onNext()
                            },
                            border = BorderStroke(2.dp, if (isDark) DuoDarkBorder else DuoGreen),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = if (isDark) Color.Transparent else Color(0x1F58CC02), contentColor = if (isDark) DuoGray else DuoGreen),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("skip_typed_btn")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.SkipNext, contentDescription = "Skip", modifier = Modifier.size(20.dp), tint = DuoGray)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Skip", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }

                        Button(
                            onClick = { checkAnswer() },
                            enabled = typedText.trim().isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DuoBlue,
                                disabledContainerColor = if (isDark) DuoDarkBorder else DuoLightGray
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.5f)
                                .height(52.dp)
                                .shadow(3.dp, RoundedCornerShape(14.dp))
                                .testTag("check_answer_btn")
                        ) {
                            Text(
                                text = "Check Answer",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PracticeSummaryScreen(
    totalQuestions: Int,
    correctCount: Int,
    modeTitle: String,
    onRestart: () -> Unit,
    onBackToSelection: () -> Unit,
    onBackHome: () -> Unit,
    isDark: Boolean,
    onReviewDifficult: (() -> Unit)? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("deutsch_lingo_prefs", android.content.Context.MODE_PRIVATE)
        if (prefs.getBoolean("sound_effects_enabled", true)) {
            com.example.audio.SoundManager.getInstance(context).playSound("completed")
        }
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray
        ),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(elevation = 4.dp, shape = RoundedCornerShape(24.dp))
            .border(2.5.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(24.dp))
            .padding(16.dp)
            .testTag("summary_card_view")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .background(
                        color = DuoGreen.copy(alpha = 0.15f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text("🏆", fontSize = 54.sp)
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "SESSION COMPLETE!",
                fontWeight = FontWeight.Black,
                fontSize = 24.sp,
                color = DuoGreen,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Amazing active recall session on your Learned Nouns!",
                fontSize = 14.sp,
                color = DuoGray,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Metrics Board
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (isDark) DuoDarkSurface else DuoSoftGray)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Correct",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DuoGreen
                    )
                    Text(
                        text = "$correctCount",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = DuoGreen
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Wrong",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DuoRed
                    )
                    Text(
                        text = "${totalQuestions - correctCount}",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = DuoRed
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Accuracy",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DuoBlueDark
                    )
                    val rate = if (totalQuestions > 0) (correctCount * 100) / totalQuestions else 0
                    Text(
                        text = "$rate%",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = DuoBlueDark
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // CTA Options
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (onReviewDifficult != null) {
                    Button(
                        onClick = onReviewDifficult,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DuoOrange
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("review_difficult_btn")
                    ) {
                        Text(
                            text = "Review Difficult Words ⚠️",
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                Button(
                    onClick = onRestart,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DuoGreen
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("restart_practice_btn")
                ) {
                    Text(
                        text = "Practice $modeTitle Again",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                Button(
                    onClick = onBackToSelection,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DuoBlue
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("try_other_mode_btn")
                ) {
                    Text(
                        text = "Try Another Mode",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                OutlinedButton(
                    onClick = onBackHome,
                    border = BorderStroke(2.dp, if (isDark) DuoDarkBorder else DuoGreen),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isDark) Color.Transparent else Color(0x1F58CC02),
                        contentColor = if (isDark) DuoDarkText else DuoGreen
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("return_home_btn")
                ) {
                    Text(
                        text = "Back to Home",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Robust spelling helper comparing typed German input with the exact noun article and word format possibilities.
 */
fun checkTypedAnswer(userInput: String, entity: VocabularyEntity): Boolean {
    val cleanInput = userInput.trim().lowercase().replace("\\s+".toRegex(), " ")

    val correctArt = entity.article.trim().lowercase()
    val correctWordNorm = normalizeGermanWord(entity.word).trim().lowercase()

    val wordWithArt = "$correctArt $correctWordNorm"

    // Set of possible matching targets mapping spelling success correctly
    val targetAnswers = mutableSetOf<String>()
    
    // Exact singular combinations
    targetAnswers.add(wordWithArt)
    targetAnswers.add(correctWordNorm) // Let them get away with omitting article if the noun itself is correct

    val plur = entity.pluralForm.trim().lowercase().replace("\\s+".toRegex(), " ")
    if (plur.isNotEmpty() && !NounHelper.isNoPluralMarker(plur)) {
        // e.g. "das buch, die bücher", "das buch, bücher", "buch, bücher"
        targetAnswers.add("$wordWithArt, $plur")
        targetAnswers.add("$wordWithArt, die $plur")
        targetAnswers.add("$wordWithArt $plur")
        targetAnswers.add("$wordWithArt die $plur")
        targetAnswers.add("$correctWordNorm, $plur")
        targetAnswers.add("$correctWordNorm $plur")
        
        if (!plur.startsWith("die ")) {
            targetAnswers.add("$wordWithArt, die $plur")
        }
    }

    return targetAnswers.any { it == cleanInput }
}

@Composable
private fun LevelSelector(
    selectedLevel: String,
    onLevelSelected: (String) -> Unit,
    isDark: Boolean
) {
    var expanded by remember { mutableStateOf(false) }
    val borderColor = if (isDark) DuoDarkBorder else DuoLightGray
    val cardBg = if (isDark) DuoDarkCard else DuoSoftGray
    val textPrimary = if (isDark) DuoDarkText else DuoSlate

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Text(
            text = "SELECT LEVEL FILTER",
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            color = DuoGray,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Box {
            Card(
                colors = CardDefaults.cardColors(containerColor = cardBg),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .border(2.dp, borderColor, RoundedCornerShape(12.dp))
                    .clickable { expanded = !expanded }
                    .testTag("level_selector_dropdown")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = "Filter",
                            tint = DuoBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Level: $selectedLevel",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            color = textPrimary
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                        contentDescription = "Dropdown indicator",
                        tint = DuoGray,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .background(if (isDark) DuoDarkCard else DuoSoftGray)
                    .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            ) {
                listOf("ALL", "A1", "A2", "B1", "B2", "C1").forEach { level ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (level == "ALL") "ALL LEVELS" else "CEFR Level $level",
                                fontWeight = if (selectedLevel == level) FontWeight.Black else FontWeight.Medium,
                                color = if (selectedLevel == level) DuoBlue else textPrimary,
                                fontSize = 13.sp
                            )
                        },
                        onClick = {
                            onLevelSelected(level)
                            expanded = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("level_menu_item_$level")
                    )
                }
            }
        }
    }
}

@Composable
fun ResumePracticeCard(
    category: String,
    level: String,
    mode: String,
    itemCount: Int,
    currentIndex: Int,
    onResume: () -> Unit,
    onReset: () -> Unit,
    isDark: Boolean
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray
        ),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(2.dp, if (isDark) DuoDarkBorder else DuoLightGray),
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .shadow(elevation = 3.dp, shape = RoundedCornerShape(20.dp))
            .testTag("resume_practice_card_noun")
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(color = DuoOrange.copy(alpha = 0.15f), shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.HourglassEmpty,
                    contentDescription = "Pending Session",
                    tint = DuoOrange,
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "UNFINISHED LESSON FOUND",
                fontWeight = FontWeight.Black,
                fontSize = 14.sp,
                color = DuoOrange,
                letterSpacing = 1.sp
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Would you like to resume your previous $category practice session or start fresh?",
                fontSize = 13.sp,
                color = DuoGray,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Quick Info board
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isDark) DuoDarkSurface else DuoSoftGray)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Level", fontSize = 11.sp, color = DuoGray, fontWeight = FontWeight.Bold)
                    Text(level, fontSize = 13.sp, color = if (isDark) Color.White else DuoSlate, fontWeight = FontWeight.ExtraBold)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Mode", fontSize = 11.sp, color = DuoGray, fontWeight = FontWeight.Bold)
                    Text(mode, fontSize = 13.sp, color = if (isDark) Color.White else DuoSlate, fontWeight = FontWeight.ExtraBold)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Progress", fontSize = 11.sp, color = DuoGray, fontWeight = FontWeight.Bold)
                    Text("${currentIndex} / $itemCount", fontSize = 13.sp, color = if (isDark) Color.White else DuoSlate, fontWeight = FontWeight.ExtraBold)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onReset,
                    border = BorderStroke(2.dp, DuoRed.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DuoRed),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset", fontWeight = FontWeight.Bold)
                    }
                }

                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = DuoGreen),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Resume", modifier = Modifier.size(18.dp), tint = Color.White)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Resume", fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun SessionSizeSelector(
    selectedSize: String,
    onSizeSelected: (String) -> Unit,
    isDark: Boolean
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Text(
            text = "SELECT SESSION SIZE",
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            color = DuoGray,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("15", "30", "50", "ALL").forEach { size ->
                val isSelected = selectedSize == size
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isSelected) DuoGreen else (if (isDark) DuoDarkCard else DuoSoftGray)
                        )
                        .border(
                            2.dp,
                            if (isSelected) DuoGreen else (if (isDark) DuoDarkBorder else DuoLightGray),
                            RoundedCornerShape(12.dp)
                        )
                        .clickable { onSizeSelected(size) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = size,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isSelected) Color.White else (if (isDark) DuoDarkText else DuoSlate),
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SrsFilterSelector(
    selectedFilter: String,
    onFilterSelected: (String) -> Unit,
    isDark: Boolean
) {
    var expanded by remember { mutableStateOf(false) }
    val borderColor = if (isDark) DuoDarkBorder else DuoLightGray
    val cardBg = if (isDark) DuoDarkCard else DuoSoftGray
    val textPrimary = if (isDark) DuoDarkText else DuoSlate

    val filterLabels = mapOf(
        "ALL" to "All Learned Words",
        "DUE" to "Due Reviews (SRS)",
        "WEAK" to "Weak Words (SRS)",
        "STABLE" to "Stable Words (SRS)",
        "NEW_LEARNED" to "New Learned Words"
    )

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Text(
            text = "SELECT SRS/MEMORY FILTER",
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            color = DuoGray,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Box {
            Card(
                colors = CardDefaults.cardColors(containerColor = cardBg),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .border(2.dp, borderColor, RoundedCornerShape(12.dp))
                    .clickable { expanded = !expanded }
                    .testTag("srs_filter_selector_dropdown")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = "SRS Filter",
                            tint = DuoOrange,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Filter: ${filterLabels[selectedFilter] ?: selectedFilter}",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            color = textPrimary
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                        contentDescription = "Dropdown indicator",
                        tint = DuoGray,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .background(if (isDark) DuoDarkCard else DuoSoftGray)
                    .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            ) {
                filterLabels.forEach { (filterVal, label) ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = label,
                                fontWeight = if (selectedFilter == filterVal) FontWeight.Black else FontWeight.Medium,
                                color = if (selectedFilter == filterVal) DuoOrange else textPrimary,
                                fontSize = 13.sp
                            )
                        },
                        onClick = {
                            onFilterSelected(filterVal)
                            expanded = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("srs_menu_item_$filterVal")
                    )
                }
            }
        }
    }
}

