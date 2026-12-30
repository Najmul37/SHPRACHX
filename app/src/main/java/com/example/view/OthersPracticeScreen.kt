package com.example.view

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import com.example.ui.theme.LocalThemeIsDark
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel
import com.example.data.database.VocabularyEntity
import com.example.data.database.PracticeSessionState
import kotlinx.coroutines.launch

@Composable
fun OthersPracticeScreen(
    viewModel: GermanLingoViewModel,
    modifier: Modifier = Modifier
) {
    val isDark = LocalThemeIsDark.current
    val allVocab by viewModel.allVocabulary.collectAsState()

    // Grab only ARCHIVED (Learned) "Others" words from the system
    val practiceOthers by remember {
        derivedStateOf {
            allVocab.filter {
                it.isArchived && !it.isDeleted &&
                !it.partOfSpeech.equals("Noun", ignoreCase = true) &&
                !it.partOfSpeech.equals("Verb", ignoreCase = true) &&
                !it.partOfSpeech.equals("Adjective", ignoreCase = true)
            }
        }
    }

    // Level Filter State
    var selectedLevel by remember { mutableStateOf("ALL") }
    var selectedSrsFilter by remember { mutableStateOf("ALL") }

    // Filtered by selected level and SRS filters
    val filteredOthersByLevel by remember {
        derivedStateOf {
            val lvlFiltered = if (selectedLevel == "ALL") {
                practiceOthers
            } else {
                practiceOthers.filter { it.cefrLevel.equals(selectedLevel, ignoreCase = true) }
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
    var selectedMode by remember { mutableStateOf("MEANING") } // "MEANING", "TYPED"
    var isShuffleMode by remember { mutableStateOf(false) }

    // Active session datasets
    var activeSessionItems by remember { mutableStateOf<List<VocabularyEntity>>(emptyList()) }
    var currentIndex by remember { mutableStateOf(0) }
    var correctCount by remember { mutableStateOf(0) }

    // Smart Adaptive track state variables
    val wrongAnswerQueue = remember { mutableStateListOf<Int>() }
    var isDifficultReview by remember { mutableStateOf(false) }
    var selectedLimitSize by remember { mutableStateOf("30") }
    var originalSessionCount by remember { mutableStateOf(0) }

    var showResumeOption by remember { mutableStateOf(false) }
    var savedSessionStateByVM by remember { mutableStateOf<PracticeSessionState?>(null) }

    fun saveSessionState() {
        if (viewModel.isCustomFilteringActive) return
        if (practiceState == "ACTIVE_SESSION" && activeSessionItems.isNotEmpty()) {
            val wordIds = activeSessionItems.map { it.id }
            val state = PracticeSessionState(
                category = "Others",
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
            viewModel.savePracticeSession("Others", selectedMode, state)
        }
    }

    fun resumeSession(state: PracticeSessionState) {
        selectedLevel = state.level
        selectedMode = state.mode
        isShuffleMode = state.isShuffle
        selectedLimitSize = state.limitSize ?: "30"
        originalSessionCount = state.originalCount ?: state.wordIds.size

        val idToVocab = practiceOthers.associateBy { it.id }
        val items = state.wordIds.mapNotNull { id -> idToVocab[id] }
        if (items.isNotEmpty()) {
            activeSessionItems = items
            currentIndex = state.currentIndex
            correctCount = state.correctCount
            wrongAnswerQueue.clear()
            state.wrongIds?.let { wrongAnswerQueue.addAll(it) }
            practiceState = "ACTIVE_SESSION"
        } else {
            viewModel.clearPracticeSession("Others", state.mode)
        }
        showResumeOption = false
    }

    fun resetSession() {
        val mode = savedSessionStateByVM?.mode ?: "MEANING"
        viewModel.clearPracticeSession("Others", mode)
        showResumeOption = false
        practiceState = "MODE_SELECTION"
    }

    // Navigation and workflow helper
    fun initSession(mode: String, shuffle: Boolean) {
        selectedMode = mode
        isShuffleMode = shuffle
        isDifficultReview = false
        wrongAnswerQueue.clear()

        val isCustom = viewModel.isCustomFilteringActive

        // 1. Filter by level or exact custom set range
        val filtered = if (isCustom) {
            (viewModel.customFilteredWords ?: emptyList()).filter { !it.isDeleted && it.isArchived }
        } else {
            if (selectedLevel == "ALL") {
                practiceOthers
            } else {
                practiceOthers.filter { it.cefrLevel.equals(selectedLevel, ignoreCase = true) }
            }
        }

        // Apply SRS filter safely (only for standard practice, not custom set ranges)
        val srsFiltered = if (isCustom) {
            filtered
        } else {
            val now = System.currentTimeMillis()
            when (selectedSrsFilter) {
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

        // 2. Smart Adaptive Prioritization ranking (preserve exact serial order in custom range mode)
        val prioritized = if (isCustom) {
            srsFiltered
        } else {
            srsFiltered.sortedWith(
                compareBy<VocabularyEntity> { !it.isConfused }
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

        // 3. Session Sizing slice (never truncate custom set ranges)
        val limited = if (isCustom || selectedLimitSize == "ALL") {
            prioritized
        } else {
            prioritized.take(selectedLimitSize.toIntOrNull() ?: 30)
        }

        // 4. Shuffle inside slice if selected
        val orderedList = if (shuffle) {
            limited.shuffled()
        } else {
            limited
        }

        activeSessionItems = orderedList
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
        val saved = viewModel.loadPracticeSession("Others", mode)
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
                        .testTag("others_practice_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Go back",
                        tint = if (isDark) Color.White else DuoSlate
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = if (practiceState == "ACTIVE_SESSION") "Others Recall Training" else "Others Practice Gym",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isDark) DuoDarkText else DuoSlate
                    )
                    if (practiceState != "ACTIVE_SESSION") {
                        Text(
                            text = "Train adverbs, prepositions, connectors & particles",
                            fontSize = 12.sp,
                            color = DuoGray,
                            fontWeight = FontWeight.Medium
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
                        category = "Others",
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
                        OthersModeSelectionScreen(
                            viewModel = viewModel,
                            learnedOthersCount = filteredOthersByLevel.size,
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
                            val word = activeSessionItems[currentIndex]
                            val resolvedWord = allVocab.find { it.id == word.id } ?: word
                            ActiveOthersSession(
                                word = resolvedWord,
                                mode = selectedMode,
                                currentIndex = currentIndex,
                                totalCount = activeSessionItems.size,
                                correctCount = correctCount,
                                onCorrectAnswer = { wasCorrect ->
                                    if (wasCorrect) {
                                        viewModel.playSound("correct")
                                        correctCount++
                                    } else {
                                        viewModel.playSound("wrong")
                                        // WRONG ANSWER REPEAT SYSTEM:
                                        if (!wrongAnswerQueue.contains(resolvedWord.id)) {
                                            wrongAnswerQueue.add(resolvedWord.id)
                                        }

                                        // Reinsert card 4 positions later
                                        val mutableItems = activeSessionItems.toMutableList()
                                        val targetIndex = minOf(currentIndex + 4, mutableItems.size)
                                        if (targetIndex > currentIndex) {
                                            mutableItems.add(targetIndex, word)
                                            activeSessionItems = mutableItems
                                        }
                                    }
                                    viewModel.recordPracticeRating(resolvedWord, if (wasCorrect) "easy" else "confused")
                                    saveSessionState()
                                },
                                onNext = {
                                    currentIndex++
                                    viewModel.logSessionProgress(
                                        screenName = "OthersPractice",
                                        currentIndex = currentIndex,
                                        sessionSize = activeSessionItems.size,
                                        wrongQueueSize = wrongAnswerQueue.size
                                    )
                                    if (currentIndex >= activeSessionItems.size) {
                                        viewModel.clearPracticeSession("Others", selectedMode)
                                        practiceState = "SUMMARY"
                                    } else {
                                        saveSessionState()
                                    }
                                },
                                isDark = isDark,
                                onSpeak = { viewModel.speakGerman(it) }
                            )
                        } else {
                            viewModel.clearPracticeSession("Others", selectedMode)
                            practiceState = "SUMMARY"
                        }
                    }
                    "SUMMARY" -> {
                        val hasMistakes = wrongAnswerQueue.isNotEmpty()
                        OthersSummaryScreen(
                            totalQuestions = originalSessionCount,
                            correctCount = correctCount,
                            modeTitle = when (selectedMode) {
                                "MEANING" -> "Others Meaning Recall"
                                else -> "Others Typed Spell Check"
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
                                    val idToVocab = practiceOthers.associateBy { it.id }
                                    val difficultItems = wrongAnswerQueue.mapNotNull { idToVocab[it] }
                                    if (difficultItems.isNotEmpty()) {
                                        activeSessionItems = difficultItems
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
fun OthersModeSelectionScreen(
    viewModel: GermanLingoViewModel,
    learnedOthersCount: Int,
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
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(2.dp, DuoGreen, RoundedCornerShape(16.dp))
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

        // Master Storage Indicator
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
                        .background(DuoRed.copy(alpha = 0.15f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("🎯", fontSize = 26.sp)
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = "Learned Miscellaneous Vault",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) DuoDarkText else DuoSlate
                    )
                    Text(
                        text = if (viewModel.isCustomFilteringActive) {
                            "${viewModel.customFilteredWords?.size ?: 0} customized practice words ready"
                        } else if (selectedLevel == "ALL") {
                            "$learnedOthersCount words mastered in total"
                        } else {
                            "$learnedOthersCount mastered words in Level $selectedLevel"
                        },
                        fontSize = 13.sp,
                        color = DuoRedDark,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Level Filter System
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

        // Session Size Filter System
        SessionSizeSelector(
            selectedSize = selectedSize,
            onSizeSelected = onSizeSelected,
            isDark = isDark
        )

        val effectiveOthersCount = if (viewModel.isCustomFilteringActive) {
            viewModel.customFilteredWords?.size ?: 0
        } else {
            learnedOthersCount
        }
        if (effectiveOthersCount == 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text("📭", fontSize = 54.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Others Storage Empty",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isDark) DuoDarkText else DuoSlate
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "To practice, learn miscellaneous words first inside Study deck, and move them to 'Learned' (Archived) by selecting 'Not Again' inside word tools!",
                        fontSize = 12.sp,
                        color = DuoGray,
                        textAlign = TextAlign.Center,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
        } else {
            // Training Card: Meaning Recall Mode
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
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(DuoBlue.copy(alpha = 0.15f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, tint = DuoBlueDark, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Meaning Recall Mode",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isDark) DuoDarkText else DuoSlate
                            )
                            Text(
                                text = "Reveal and recall translations mentally",
                                fontSize = 11.sp,
                                color = DuoGray
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Flip German cards to disclose their English and Bangla meanings. Perfect for self-testing spelling rules or lexical recall.",
                        fontSize = 12.sp,
                        color = DuoGray,
                        lineHeight = 16.sp
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = { onStartMode("MEANING") },
                        colors = ButtonDefaults.buttonColors(containerColor = DuoBlue),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("start_others_meaning_practice_btn")
                    ) {
                        Text("START MEANING RECALL", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    }
                }
            }

            // Training Card: Typing Recall Mode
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
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(DuoGreen.copy(alpha = 0.15f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Keyboard, contentDescription = null, tint = DuoGreenDark, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Typing Recall Mode",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isDark) DuoDarkText else DuoSlate
                            )
                            Text(
                                text = "Type correct German spelling manually",
                                fontSize = 11.sp,
                                color = DuoGray
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Enter the correct German word matching shown definitions. Builds spelling muscle-memory and accurate keyboard output.",
                        fontSize = 12.sp,
                        color = DuoGray,
                        lineHeight = 16.sp
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = { onStartMode("TYPED") },
                        colors = ButtonDefaults.buttonColors(containerColor = DuoGreen),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("start_others_typed_practice_btn")
                    ) {
                        Text("START TYPED SPELL CHECK", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    }
                }
            }

            // Shuffle Option Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isDark) DuoDarkCard else DuoSoftGray)
                    .border(1.5.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(16.dp))
                    .clickable { onShuffleChange(!isShuffleMode) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Shuffle toggle icon",
                        tint = DuoRedDark,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Shuffle Deck Order",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) DuoDarkText else DuoSlate
                        )
                        Text(
                            text = "Randomize sequence order for better memory recall",
                            fontSize = 11.sp,
                            color = DuoGray
                        )
                    }
                }
                Switch(
                    checked = isShuffleMode,
                    onCheckedChange = onShuffleChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = DuoGreen,
                        checkedTrackColor = DuoGreenLight,
                        uncheckedThumbColor = DuoGray,
                        uncheckedTrackColor = if (isDark) DuoDarkBorder else DuoLightGray
                    ),
                    modifier = Modifier.testTag("others_shuffle_toggle")
                )
            }
        }
    }
}

@Composable
fun ActiveOthersSession(
    word: VocabularyEntity,
    mode: String,
    currentIndex: Int,
    totalCount: Int,
    correctCount: Int,
    onCorrectAnswer: (Boolean) -> Unit,
    onNext: () -> Unit,
    isDark: Boolean,
    onSpeak: (String) -> Unit
) {
    val progressPercent = if (totalCount > 0) (currentIndex + 1).toFloat() / totalCount.toFloat() else 1f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Progress header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Vessel card ${currentIndex + 1} of $totalCount",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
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
            color = DuoRed,
            trackColor = if (isDark) DuoDarkBorder else DuoLightGray
        )

        Spacer(modifier = Modifier.height(4.dp))

        key(currentIndex) {
            when (mode) {
                "MEANING" -> {
                    OthersMeaningRecallCard(
                        word = word,
                        onCorrectAnswer = onCorrectAnswer,
                        onNext = onNext,
                        isDark = isDark,
                        onSpeak = onSpeak,
                        modifier = Modifier.weight(1f)
                    )
                }
                "TYPED" -> {
                    OthersTypedRecallCard(
                        word = word,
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
fun OthersMeaningRecallCard(
    word: VocabularyEntity,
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
            .testTag("others_meaning_recall_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (!isFlipped) "MENTAL SPELLING INQUIRY" else "ANSWER DISCLOSED",
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                color = DuoGray,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(top = 8.dp)
            )

            // Dynamic card aspect tags depending on partOfSpeech
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(DuoRed.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "POS: ${word.partOfSpeech}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DuoRedDark
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(DuoBlue.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "CEFR: ${word.cefrLevel}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DuoBlueDark
                    )
                }
            }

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
                    label = "OthersFlip"
                ) { flipped ->
                    if (!flipped) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = word.word,
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isDark) Color.White else DuoSlate,
                                textAlign = TextAlign.Center,
                                lineHeight = 40.sp,
                                modifier = Modifier.testTag("others_meaning_german_word")
                            )
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = "German Word",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = DuoGray
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = word.word,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (isDark) Color.White else DuoSlate,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(
                                    onClick = { onSpeak(word.word) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.VolumeUp,
                                        contentDescription = "Speak Word",
                                        tint = DuoBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            HorizontalDivider(color = if (isDark) DuoDarkBorder else DuoLightGray, modifier = Modifier.padding(vertical = 4.dp))

                            Text(
                                text = "English Meaning",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = DuoGray
                            )
                            Text(
                                text = word.englishMeaning,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = DuoBlueDark,
                                textAlign = TextAlign.Center
                            )

                            Text(
                                text = "Bangla Meaning",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = DuoGray
                            )
                            Text(
                                text = word.banglaMeaning,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = DuoGreenDark,
                                textAlign = TextAlign.Center
                            )

                            if (word.exampleSentence.isNotEmpty()) {
                                HorizontalDivider(color = if (isDark) DuoDarkBorder else DuoLightGray, modifier = Modifier.padding(vertical = 4.dp))
                                Text(
                                    text = "EXAMPLE SENTENCE",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = DuoGray
                                )
                                Text(
                                    text = word.exampleSentence,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isDark) DuoDarkText else DuoSlate,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 18.sp
                                )
                                if (word.exampleTranslation.isNotEmpty()) {
                                    Text(
                                        text = word.exampleTranslation,
                                        fontSize = 11.sp,
                                        color = DuoGray,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Action Buttons
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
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
                                .testTag("others_skip_meaning_btn")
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
                                .testTag("others_reveal_answer_btn")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = "Reveal answer details",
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
                                .testTag("others_self_grade_confused")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.Clear, "Confused", tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Confused",
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    fontSize = 14.sp
                                )
                            }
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
                                .weight(1.4f)
                                .height(50.dp)
                                .shadow(3.dp, RoundedCornerShape(14.dp))
                                .testTag("others_self_grade_gotit")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.Check, "Got it!", tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Got it!",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OthersTypedRecallCard(
    word: VocabularyEntity,
    onCorrectAnswer: (Boolean) -> Unit,
    onNext: () -> Unit,
    isDark: Boolean,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var typedInput by remember { mutableStateOf("") }
    var hasChecked by remember { mutableStateOf(false) }
    var isAnswerCorrect by remember { mutableStateOf(false) }

    val focusManager = LocalFocusManager.current

    val expectedClean = remember(word) { word.word.trim().lowercase() }

    fun verifyAnswer() {
        if (hasChecked) return
        val currentInputClean = typedInput.trim().lowercase()
        isAnswerCorrect = currentInputClean == expectedClean
        hasChecked = true
        focusManager.clearFocus()
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray
        ),
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 4.dp, shape = RoundedCornerShape(24.dp))
            .border(2.5.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(24.dp))
            .testTag("others_typed_recall_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "TYPOGRAPHICAL SPELLING TEST",
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                color = DuoGray,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(top = 8.dp)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Translate this word into German:",
                    fontSize = 14.sp,
                    color = DuoGray,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = word.englishMeaning,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    color = DuoBlueDark,
                    textAlign = TextAlign.Center,
                    lineHeight = 34.sp
                )

                Text(
                    text = word.banglaMeaning,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = DuoGreenDark,
                    textAlign = TextAlign.Center,
                    lineHeight = 30.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Answer Status Callout Output Card
                if (hasChecked) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isAnswerCorrect) DuoGreenLight.copy(alpha = 0.5f) else DuoRedLight.copy(alpha = 0.5f)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.5.dp,
                                if (isAnswerCorrect) DuoGreen else DuoRed,
                                RoundedCornerShape(12.dp)
                            )
                            .padding(vertical = 12.dp, horizontal = 16.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isAnswerCorrect) Icons.Default.CheckCircle else Icons.Default.Cancel,
                                    contentDescription = if (isAnswerCorrect) "Correct" else "Incorrect",
                                    tint = if (isAnswerCorrect) DuoGreenDark else DuoRedDark,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isAnswerCorrect) "Awesome! Splendid Spelling!" else "Oops! Incorrect Spelling",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isAnswerCorrect) DuoGreenDark else DuoRedDark,
                                    fontSize = 14.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "Expected German Word: ${word.word}",
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) Color.White else DuoSlate,
                                    fontSize = 16.sp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                IconButton(
                                    onClick = { onSpeak(word.word) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.VolumeUp,
                                        contentDescription = "Speak Word",
                                        tint = DuoBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = typedInput,
                        onValueChange = { typedInput = it },
                        placeholder = { Text("Type correct German spelling...", fontSize = 14.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { verifyAnswer() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = if (isDark) Color.White else DuoSlate,
                            unfocusedTextColor = if (isDark) Color.White else DuoSlate,
                            focusedBorderColor = DuoGreen,
                            unfocusedBorderColor = if (isDark) DuoDarkBorder else DuoLightGray,
                            focusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray,
                            unfocusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray
                        ),
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .testTag("others_practice_typed_input")
                    )
                }

                if (word.exampleSentence.isNotEmpty() && hasChecked) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "e.g., ${word.exampleSentence}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = DuoGray,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Keyboard/Action bottom buttons
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!hasChecked) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                isAnswerCorrect = false
                                hasChecked = true
                                verifyAnswer()
                            },
                            border = BorderStroke(2.dp, if (isDark) DuoDarkBorder else DuoGreen),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = if (isDark) Color.Transparent else Color(0x1F58CC02), contentColor = if (isDark) DuoGray else DuoGreen),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("others_typed_skip_btn")
                        ) {
                            Text("Skip", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }

                        Button(
                            onClick = { verifyAnswer() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DuoGreen
                            ),
                            shape = RoundedCornerShape(14.dp),
                            enabled = typedInput.isNotBlank(),
                            modifier = Modifier
                                .weight(1.5f)
                                .height(52.dp)
                                .shadow(3.dp, RoundedCornerShape(14.dp))
                                .testTag("others_typed_verify_btn")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.Spellcheck, contentDescription = "Check spelling", tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Verify Answer",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = Color.White
                                )
                            }
                        }
                    }
                } else {
                    Button(
                        onClick = {
                            onCorrectAnswer(isAnswerCorrect)
                            onNext()
                            typedInput = ""
                            hasChecked = false
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DuoGreen
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .shadow(3.dp, RoundedCornerShape(14.dp))
                            .testTag("others_typed_next_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "NEXT CARD",
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(Icons.Default.ArrowForward, contentDescription = "Next")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OthersSummaryScreen(
    totalQuestions: Int,
    correctCount: Int,
    modeTitle: String,
    onRestart: () -> Unit,
    onBackToSelection: () -> Unit,
    onBackHome: () -> Unit,
    isDark: Boolean,
    onReviewDifficult: (() -> Unit)? = null
) {
    val scorePercentage = if (totalQuestions > 0) ((correctCount.toFloat() / totalQuestions.toFloat()) * 100).toInt() else 100

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(modifier = Modifier.height(20.dp))

        Box(
            modifier = Modifier.size(100.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DuoGreen.copy(alpha = 0.15f), CircleShape)
            )
            Text("🏆", fontSize = 54.sp)
        }

        Text(
            text = "Training Complete!",
            fontWeight = FontWeight.Black,
            fontSize = 24.sp,
            color = if (isDark) Color.White else DuoSlate,
            textAlign = TextAlign.Center
        )

        Text(
            text = modeTitle,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = DuoGray,
            textAlign = TextAlign.Center
        )

        // Visual Score Badge Card
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (isDark) DuoDarkCard else DuoSoftGray
            ),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .shadow(elevation = 2.dp, shape = RoundedCornerShape(20.dp))
                .border(2.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(20.dp))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Accuracy", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = DuoGray)
                        Text("$scorePercentage%", fontSize = 24.sp, fontWeight = FontWeight.Black, color = DuoGreenDark)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Session Score", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = DuoGray)
                        Text("$correctCount / $totalQuestions", fontSize = 24.sp, fontWeight = FontWeight.Black, color = DuoBlueDark)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("XP Earned", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = DuoGray)
                        Text("+${totalQuestions * 10}", fontSize = 24.sp, fontWeight = FontWeight.Black, color = DuoOrangeDark)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Action Options
        if (onReviewDifficult != null) {
            DuoButton(
                onClick = onReviewDifficult,
                backgroundColor = DuoOrange,
                shadowColor = DuoOrangeDark,
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .testTag("others_practice_summary_review_btn")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, "Review icon", tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("REVIEW DIFFICULT WORDS ⚠️", fontWeight = FontWeight.Black, fontSize = 15.sp)
                }
            }
        }

        DuoButton(
            onClick = onRestart,
            backgroundColor = DuoGreen,
            shadowColor = DuoGreenDark,
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .testTag("others_practice_summary_retry_btn")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Replay, "Retry icon", tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text("REPLAY SESSION", fontWeight = FontWeight.Black, fontSize = 15.sp)
            }
        }

        DuoButton(
            onClick = onBackToSelection,
            backgroundColor = DuoBlue,
            shadowColor = DuoBlueDark,
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .testTag("others_practice_summary_backselection_btn")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.ArrowBack, "Back icon", tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text("CHANGE TRAINING GAME", fontWeight = FontWeight.Black, fontSize = 15.sp)
            }
        }

        OutlinedButton(
            onClick = onBackHome,
            border = BorderStroke(2.dp, if (isDark) DuoDarkBorder else DuoLightGray),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = DuoGray),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .height(50.dp)
                .testTag("others_practice_summary_backhub_btn")
        ) {
            Text("Go back to Practice Hub", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
    }
}

@Composable
private fun LevelSelector(
    selectedLevel: String,
    onLevelSelected: (String) -> Unit,
    isDark: Boolean
) {
    val levels = listOf("ALL", "A1", "A2", "B1", "B2", "C1")

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Select CEFR Level Deck:",
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            color = DuoGray,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            levels.forEach { level ->
                val isSelected = selectedLevel == level
                val bg = if (isSelected) {
                    DuoGreen.copy(alpha = 0.12f)
                } else if (isDark) {
                    DuoDarkCard
                } else {
                    Color.White
                }
                val borderCol = if (isSelected) {
                    DuoGreen
                } else if (isDark) {
                    DuoDarkBorder
                } else {
                    DuoLightGray
                }
                val textCol = if (isSelected) {
                    DuoGreenDark
                } else if (isDark) {
                    Color.White
                } else {
                    DuoSlate
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(bg)
                        .border(
                            1.5.dp,
                            borderCol,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onLevelSelected(level) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("others_level_tab_$level")
                ) {
                    Text(
                        text = level,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        color = textCol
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
