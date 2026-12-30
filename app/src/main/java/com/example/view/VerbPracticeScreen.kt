package com.example.view

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel
import com.example.data.database.VocabularyEntity
import com.example.data.database.PracticeSessionState
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke

data class VerbSessionItem(
    val verb: VocabularyEntity,
    val frontAspect: String,
    val backAspect: String
)

fun VocabularyEntity.matchesGrammarFilter(filter: String): Boolean {
    if (filter == "ALL") return true
    return try {
        when (filter) {
            "Akk" -> {
                val hasAkkInForm = grammarForm.contains("Akk", ignoreCase = true)
                val hasAkkNote = GrammarNotesSystem.getGrammarNote(this)?.case == "Akk"
                val hasAkkVerbHelper = VerbHelper.getVerbInfo(this).grammarNotes.any { it.case == "Akk" }
                hasAkkInForm || hasAkkNote || hasAkkVerbHelper
            }
            "Dat" -> {
                val hasDatInForm = grammarForm.contains("Dat", ignoreCase = true)
                val hasDatNote = GrammarNotesSystem.getGrammarNote(this)?.case == "Dat"
                val hasDatVerbHelper = VerbHelper.getVerbInfo(this).grammarNotes.any { it.case == "Dat" }
                hasDatInForm || hasDatNote || hasDatVerbHelper
            }
            "Ref" -> {
                val wordPos = word.trim().lowercase()
                val wordHasSich = wordPos.contains("sich")
                val isRefNote = GrammarNotesSystem.getGrammarNote(this)?.isReflexive == true
                val isRefVerbHelper = VerbHelper.getVerbInfo(this).verbTypes.contains("Reflexive Verb")
                wordHasSich || isRefNote || isRefVerbHelper
            }
            "Gen" -> {
                grammarForm.contains("Gen", ignoreCase = true) || grammarForm.contains("Genitiv", ignoreCase = true)
            }
            "Akk+Dat" -> {
                val hasAkk = grammarForm.contains("Akk", ignoreCase = true) || 
                             GrammarNotesSystem.getGrammarNote(this)?.case == "Akk" || 
                             VerbHelper.getVerbInfo(this).grammarNotes.any { it.case == "Akk" }
                val hasDat = grammarForm.contains("Dat", ignoreCase = true) || 
                             GrammarNotesSystem.getGrammarNote(this)?.case == "Dat" || 
                             VerbHelper.getVerbInfo(this).grammarNotes.any { it.case == "Dat" }
                val hasBothInForm = grammarForm.contains("Akk", ignoreCase = true) && grammarForm.contains("Dat", ignoreCase = true)
                hasBothInForm || (hasAkk && hasDat)
            }
            "Trennbar" -> {
                VerbHelper.getVerbInfo(this).verbTypes.contains("Trennbar")
            }
            "Irregular" -> {
                VerbHelper.getVerbInfo(this).verbTypes.contains("Irregular Verb")
            }
            else -> false
        }
    } catch (e: Exception) {
        false
    }
}

@Composable
fun VerbPracticeScreen(
    viewModel: GermanLingoViewModel,
    modifier: Modifier = Modifier
) {
    val isDark = LocalThemeIsDark.current
    val allVocab by viewModel.allVocabulary.collectAsState()

    // Filter only master / learned verbs
    val practiceVerbs by remember {
        derivedStateOf {
            allVocab.filter {
                it.isArchived && !it.isDeleted && it.partOfSpeech.equals("Verb", ignoreCase = true)
            }
        }
    }

    // Level Filter State
    var selectedLevel by remember { mutableStateOf("ALL") }
    var selectedSrsFilter by remember { mutableStateOf("ALL") }
    var selectedGrammarFilter by remember { mutableStateOf("ALL") }

    // Filtered by selected level, SRS and grammar filters
    val filteredVerbsByLevel by remember {
        derivedStateOf {
            val lvlFiltered = if (selectedLevel == "ALL") {
                practiceVerbs
            } else {
                practiceVerbs.filter { it.cefrLevel.equals(selectedLevel, ignoreCase = true) }
            }
            val now = System.currentTimeMillis()
            val srsFiltered = when (selectedSrsFilter) {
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
            if (selectedGrammarFilter == "ALL") {
                srsFiltered
            } else {
                srsFiltered.filter { it.matchesGrammarFilter(selectedGrammarFilter) }
            }
        }
    }

    // State managers
    var practiceState by remember { mutableStateOf("MODE_SELECTION") } // "MODE_SELECTION", "ACTIVE_SESSION", "SUMMARY"
    var selectedMode by remember { mutableStateOf("MEANING") } // "MEANING", "TYPED"
    var isShuffleMode by remember { mutableStateOf(false) }

    // Selected aspect fields (Question on front, Answer on back)
    var frontAspect by remember { mutableStateOf("Bangla / English") }
    var backAspect by remember { mutableStateOf("Verb") }

    // Session-active datasets
    var activeSessionItems by remember { mutableStateOf<List<VerbSessionItem>>(emptyList()) }
    var currentIndex by remember { mutableStateOf(0) }
    var correctCount by remember { mutableStateOf(0) }

    // Smart Adaptive state trackers
    val wrongAnswerQueue = remember { mutableStateListOf<Int>() }
    var isDifficultReview by remember { mutableStateOf(false) }
    var selectedLimitSize by remember { mutableStateOf("30") }
    var originalSessionCount by remember { mutableStateOf(0) }

    var showResumeOption by remember { mutableStateOf(false) }
    var savedSessionStateByVM by remember { mutableStateOf<PracticeSessionState?>(null) }

    fun saveSessionState() {
        if (viewModel.isCustomFilteringActive) return
        if (practiceState == "ACTIVE_SESSION" && activeSessionItems.isNotEmpty()) {
            val wordIds = activeSessionItems.map { it.verb.id }
            val state = PracticeSessionState(
                category = "Verb",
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
            viewModel.savePracticeSession("Verb", selectedMode, state)
        }
    }

    fun resumeSession(state: PracticeSessionState) {
        selectedLevel = state.level
        selectedMode = state.mode
        isShuffleMode = state.isShuffle
        selectedLimitSize = state.limitSize ?: "30"
        originalSessionCount = state.originalCount ?: state.wordIds.size

        val idToVocab = practiceVerbs.associateBy { it.id }
        val items = state.wordIds.mapNotNull { id -> idToVocab[id] }
        if (items.isNotEmpty()) {
            activeSessionItems = items.map { VerbSessionItem(it, frontAspect, backAspect) }
            currentIndex = state.currentIndex
            correctCount = state.correctCount
            wrongAnswerQueue.clear()
            state.wrongIds?.let { wrongAnswerQueue.addAll(it) }
            practiceState = "ACTIVE_SESSION"
        } else {
            viewModel.clearPracticeSession("Verb", state.mode)
        }
        showResumeOption = false
    }

    fun resetSession() {
        val mode = savedSessionStateByVM?.mode ?: "MEANING"
        viewModel.clearPracticeSession("Verb", mode)
        showResumeOption = false
        practiceState = "MODE_SELECTION"
    }

    // If front changes to back, flip back's aspect safely
    LaunchedEffect(frontAspect) {
        if (frontAspect == backAspect) {
            backAspect = listOf("Bangla / English", "Verb", "Präteritum", "Perfekt")
                .first { it != frontAspect }
        }
    }

    // Init training session
    fun initSession(mode: String, shuffle: Boolean) {
        selectedMode = mode
        isShuffleMode = shuffle
        isDifficultReview = false
        wrongAnswerQueue.clear()

        val isCustom = viewModel.isCustomFilteringActive

        // 1. Filter by level or exact custom set range
        var filteredList = if (isCustom) {
            (viewModel.customFilteredWords ?: emptyList()).filter { !it.isDeleted && it.isArchived }
        } else {
            if (selectedLevel == "ALL") {
                practiceVerbs
            } else {
                practiceVerbs.filter { it.cefrLevel.equals(selectedLevel, ignoreCase = true) }
            }
        }
        
        // Apply SRS filter safely (only for standard practice, not custom set ranges)
        if (!isCustom) {
            val now = System.currentTimeMillis()
            filteredList = when (selectedSrsFilter) {
                "DUE" -> {
                    filteredList.filter {
                        val next = it.nextReview ?: it.nextReviewTimestamp
                        next <= now
                    }
                }
                "WEAK" -> {
                    filteredList.filter {
                        val strength = it.memoryStrength ?: 0.0
                        strength <= 2.0
                    }
                }
                "STABLE" -> {
                    filteredList.filter {
                        val strength = it.memoryStrength ?: 0.0
                        strength > 2.0
                    }
                }
                "NEW_LEARNED" -> {
                    filteredList.filter {
                        val state = it.srsState ?: "learning"
                        state == "learning" || it.lastReviewedAt == null || it.lastReviewedAt == 0L
                    }
                }
                else -> filteredList
            }
        }
        
        // Apply Grammar filter safely
        if (selectedGrammarFilter != "ALL" && !isCustom) {
            filteredList = filteredList.filter { it.matchesGrammarFilter(selectedGrammarFilter) }
        }
        
        // 2. Filter by aspect requirements to isolate datasets (avoid blanks if certain aspects are empty)
        filteredList = filteredList.filter { verb ->
            var keep = true
            if (frontAspect == "Präteritum" || backAspect == "Präteritum") {
                keep = keep && verb.praeteritumForm.isNotBlank()
            }
            if (frontAspect == "Perfekt" || backAspect == "Perfekt") {
                keep = keep && verb.perfektForm.isNotBlank()
            }
            keep
        }

        // 3. Smart Adaptive Prioritization ranking (preserve exact serial order in custom range mode)
        val prioritized = if (isCustom) {
            filteredList
        } else {
            filteredList.sortedWith(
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

        // 4. Session Sizing slice (never truncate custom set ranges)
        val limited = if (isCustom || selectedLimitSize == "ALL") {
            prioritized
        } else {
            prioritized.take(selectedLimitSize.toIntOrNull() ?: 30)
        }
        
        // 5. Smart Shuffle inside slice if selected
        val finalOrderedList = if (shuffle) limited.shuffled() else limited
        
        // 6. Map to Session items (isolated front/back aspects - DO NOT randomize on shuffle)
        activeSessionItems = finalOrderedList.map { verb ->
            VerbSessionItem(verb, frontAspect, backAspect)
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
        val saved = viewModel.loadPracticeSession("Verb", mode)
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
                        .testTag("verb_practice_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Go back",
                        tint = if (isDark) Color.White else DuoSlate
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (practiceState == "ACTIVE_SESSION") "Verb Training Session" else "Verb Practice Gym",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isDark) DuoDarkText else DuoSlate
                    )
                    if (practiceState != "ACTIVE_SESSION") {
                        if (selectedGrammarFilter != "ALL") {
                            Text(
                                text = "Grammar: #$selectedGrammarFilter",
                                fontSize = 12.sp,
                                color = DuoOrangeDark,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Text(
                                text = "Build split-second German verb conjugation instincts",
                                fontSize = 12.sp,
                                color = DuoGray,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                if (practiceState != "ACTIVE_SESSION") {
                    var isGrammarFilterDialogOpen by remember { mutableStateOf(false) }

                    IconButton(
                        onClick = { isGrammarFilterDialogOpen = true },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (isDark) DuoDarkCard else DuoSoftGray)
                            .border(
                                width = 1.dp,
                                color = if (selectedGrammarFilter != "ALL") DuoOrange else (if (isDark) DuoDarkBorder else DuoLightGray),
                                shape = CircleShape
                            )
                            .testTag("verb_grammar_filter_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = "Verb Grammar Filter",
                            tint = if (selectedGrammarFilter != "ALL") DuoOrange else (if (isDark) Color.White else DuoSlate)
                        )
                    }

                    if (isGrammarFilterDialogOpen) {
                        VerbGrammarFilterDialog(
                            currentFilter = selectedGrammarFilter,
                            onDismiss = { isGrammarFilterDialogOpen = false },
                            onApply = { newFilter ->
                                selectedGrammarFilter = newFilter
                                isGrammarFilterDialogOpen = false
                            },
                            isDark = isDark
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
                        category = "Verb",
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
                        VerbModeSelectionScreen(
                            viewModel = viewModel,
                            learnedVerbCount = filteredVerbsByLevel.size,
                            selectedLevel = selectedLevel,
                            onLevelChange = { selectedLevel = it },
                            selectedSrsFilter = selectedSrsFilter,
                            onSrsFilterChange = { selectedSrsFilter = it },
                            isShuffleMode = isShuffleMode,
                            onShuffleChange = { isShuffleMode = it },
                            frontAspect = frontAspect,
                            onFrontAspectChange = { frontAspect = it },
                            backAspect = backAspect,
                            onBackAspectChange = { backAspect = it },
                            onStartMode = { mode -> handleModeSelection(mode) },
                            isDark = isDark,
                            selectedSize = selectedLimitSize,
                            onSizeSelected = { selectedLimitSize = it }
                        )
                    }
                    "ACTIVE_SESSION" -> {
                        if (currentIndex < activeSessionItems.size) {
                            val sessionItem = activeSessionItems[currentIndex]
                            val resolvedVerb = allVocab.find { it.id == sessionItem.verb.id } ?: sessionItem.verb
                            ActiveVerbPracticeSession(
                                verb = resolvedVerb,
                                mode = selectedMode,
                                frontAspect = sessionItem.frontAspect,
                                backAspect = sessionItem.backAspect,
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
                                        if (!wrongAnswerQueue.contains(resolvedVerb.id)) {
                                            wrongAnswerQueue.add(resolvedVerb.id)
                                        }

                                        // Reinsert card 4 slots later
                                        val mutableItems = activeSessionItems.toMutableList()
                                        val targetIndex = minOf(currentIndex + 4, mutableItems.size)
                                        if (targetIndex > currentIndex) {
                                            mutableItems.add(targetIndex, sessionItem)
                                            activeSessionItems = mutableItems
                                        }
                                    }
                                    viewModel.recordPracticeRating(resolvedVerb, if (wasCorrect) "easy" else "confused")
                                    saveSessionState()
                                },
                                onNext = {
                                    currentIndex++
                                    viewModel.logSessionProgress(
                                        screenName = "VerbPractice",
                                        currentIndex = currentIndex,
                                        sessionSize = activeSessionItems.size,
                                        wrongQueueSize = wrongAnswerQueue.size
                                    )
                                    if (currentIndex >= activeSessionItems.size) {
                                        viewModel.clearPracticeSession("Verb", selectedMode)
                                        practiceState = "SUMMARY"
                                    } else {
                                        saveSessionState()
                                    }
                                },
                                isDark = isDark,
                                onSpeak = { viewModel.speakGerman(it) }
                            )
                        } else {
                            viewModel.clearPracticeSession("Verb", selectedMode)
                            practiceState = "SUMMARY"
                        }
                    }
                    "SUMMARY" -> {
                        val hasMistakes = wrongAnswerQueue.isNotEmpty()
                        PracticeSummaryScreen(
                            totalQuestions = originalSessionCount,
                            correctCount = correctCount,
                            modeTitle = when (selectedMode) {
                                "MEANING" -> "Verb Meaning Recall"
                                else -> "Verb Typed Spell Check"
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
                                    val idToVocab = practiceVerbs.associateBy { it.id }
                                    val difficultItems = wrongAnswerQueue.mapNotNull { idToVocab[it] }
                                    if (difficultItems.isNotEmpty()) {
                                        activeSessionItems = difficultItems.map { VerbSessionItem(it, frontAspect, backAspect) }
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
fun VerbModeSelectionScreen(
    viewModel: GermanLingoViewModel,
    learnedVerbCount: Int,
    selectedLevel: String,
    onLevelChange: (String) -> Unit,
    selectedSrsFilter: String,
    onSrsFilterChange: (String) -> Unit,
    isShuffleMode: Boolean,
    onShuffleChange: (Boolean) -> Unit,
    frontAspect: String,
    onFrontAspectChange: (String) -> Unit,
    backAspect: String,
    onBackAspectChange: (String) -> Unit,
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
        // Verb library master count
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
                    Text("⚡", fontSize = 26.sp)
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = "Learned Verb Vault",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) DuoDarkText else DuoSlate
                    )
                    Text(
                        text = if (viewModel.isCustomFilteringActive) {
                            "${viewModel.customFilteredWords?.size ?: 0} customized practice words ready"
                        } else if (selectedLevel == "ALL") {
                            "$learnedVerbCount verbs mastered in total"
                        } else {
                            "$learnedVerbCount mastered verbs in Level $selectedLevel"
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

        val effectiveVerbCount = if (viewModel.isCustomFilteringActive) {
            viewModel.customFilteredWords?.size ?: 0
        } else {
            learnedVerbCount
        }
        if (effectiveVerbCount == 0) {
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
                        text = "Verb Storage Empty",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isDark) DuoDarkText else DuoSlate
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "To practice verbs, learn new verbs first from the Study deck, and move them to 'Learned' (Archived) by selecting 'Not Again' inside word tools!",
                        fontSize = 13.sp,
                        color = DuoGray,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                }
            }
            return
        }

        // 2-field Direction Selection Card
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
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🎯", fontSize = 20.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Configure Practice Direction",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isDark) DuoDarkText else DuoSlate
                    )
                }

                AspectSelectionRow(
                    title = "FRONT SIDE (Shown Prompt)",
                    selectedAspect = frontAspect,
                    onAspectSelected = onFrontAspectChange,
                    isDark = isDark
                )

                AspectSelectionRow(
                    title = "BACK SIDE (Expected Goal)",
                    selectedAspect = backAspect,
                    onAspectSelected = onBackAspectChange,
                    excludeAspect = frontAspect,
                    isDark = isDark
                )
            }
        }

        // Shuffle Mode Toggle Row
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (isDark) DuoDarkCard else DuoSoftGray
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .shadow(elevation = 1.dp, shape = RoundedCornerShape(16.dp))
                .border(2.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(16.dp))
                .clickable { onShuffleChange(!isShuffleMode) }
                .testTag("verb_shuffle_mode_row")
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
                        contentDescription = "Shuffle Verbs",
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
                            text = "Randomizes sequence of practicing cards",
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
                    modifier = Modifier.testTag("verb_shuffle_switch")
                )
            }
        }

        Text(
            text = "CHOOSE PRACTICE TYPE",
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            color = DuoGray,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(top = 4.dp)
        )

        // Practice Mode 1: Meaning Recall
        ModeSelectionCard(
            title = "1. Meaning Recall",
            desc = "Mental memory review. Reveal translations and verb aspects without keyboard typing.",
            emoji = "💭",
            accentColor = DuoBlue,
            onClick = { onStartMode("MEANING") },
            isDark = isDark,
            testTag = "verb_mode_card_meaning"
        )

        // Practice Mode 2: Typed Recall
        ModeSelectionCard(
            title = "2. Typed Recall",
            desc = "Manual active spelling drill with smart space & case-insensitive match correction.",
            emoji = "⌨️",
            accentColor = DuoYellowDark,
            onClick = { onStartMode("TYPED") },
            isDark = isDark,
            testTag = "verb_mode_card_typed"
        )
    }
}

@Composable
fun AspectSelectionRow(
    title: String,
    selectedAspect: String,
    onAspectSelected: (String) -> Unit,
    excludeAspect: String? = null,
    isDark: Boolean
) {
    val options = listOf("Bangla / English", "Verb", "Präteritum", "Perfekt")
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = DuoGray,
            letterSpacing = 0.5.sp
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { option ->
                val isSelected = selectedAspect == option
                val isExcluded = excludeAspect == option

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            when {
                                isSelected -> DuoBlue
                                isExcluded -> if (isDark) DuoDarkBorder.copy(alpha = 0.4f) else DuoLightGray.copy(alpha = 0.4f)
                                else -> if (isDark) DuoDarkCard else DuoSoftGray
                            }
                        )
                        .border(
                            width = 2.dp,
                            color = when {
                                isSelected -> DuoBlueDark
                                isExcluded -> Color.Transparent
                                else -> if (isDark) DuoDarkBorder else DuoLightGray
                            },
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable(enabled = !isExcluded) {
                            onAspectSelected(option)
                        }
                        .testTag("aspect_pill_${option.replace(" ", "_").replace("/", "_")}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (option) {
                            "Bangla / English" -> "Meaning"
                            "Verb" -> "Infinitive"
                            else -> option
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = when {
                            isSelected -> Color.White
                            isExcluded -> DuoGray.copy(alpha = 0.4f)
                            else -> if (isDark) DuoDarkText else DuoSlate
                        },
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun ColumnScope.ActiveVerbPracticeSession(
    verb: VocabularyEntity,
    mode: String,
    frontAspect: String,
    backAspect: String,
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
        // Status progress bar details row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Verb Card ${currentIndex + 1} of $totalCount",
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

        Spacer(modifier = Modifier.height(4.dp))

        key(currentIndex) {
            when (mode) {
                "MEANING" -> {
                    VerbMeaningRecallCard(
                        verb = verb,
                        frontAspect = frontAspect,
                        backAspect = backAspect,
                        onCorrectAnswer = onCorrectAnswer,
                        onNext = onNext,
                        isDark = isDark,
                        onSpeak = onSpeak,
                        modifier = Modifier.weight(1f)
                    )
                }
                "TYPED" -> {
                    VerbTypedRecallCard(
                        verb = verb,
                        frontAspect = frontAspect,
                        backAspect = backAspect,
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
fun VerbMeaningRecallCard(
    verb: VocabularyEntity,
    frontAspect: String,
    backAspect: String,
    onCorrectAnswer: (Boolean) -> Unit,
    onNext: () -> Unit,
    isDark: Boolean,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var isFlipped by remember { mutableStateOf(false) }

    val verbInfo = remember(verb) { VerbHelper.getVerbInfo(verb) }
    val frontValue = remember(verb, frontAspect) { getVerbFieldValue(verb, frontAspect) }
    val backValue = remember(verb, backAspect) { getVerbFieldValue(verb, backAspect) }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray
        ),
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 4.dp, shape = RoundedCornerShape(24.dp))
            .border(2.5.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(24.dp))
            .testTag("verb_meaning_recall_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Front indicator
            Text(
                text = if (!isFlipped) "MENTAL SPELLING INQUIRY" else "ANSWER DISCLOSED",
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                color = DuoGray,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(top = 8.dp)
            )

            // Prompt aspect tags
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(DuoBlue.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "From: $frontAspect",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DuoBlueDark
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(DuoOrange.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "To: $backAspect",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DuoOrangeDark
                    )
                }
            }

            // Animate transition between front card and flipped status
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
                    label = "VerbFlip"
                ) { flipped ->
                    if (!flipped) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = frontValue,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Black,
                                color = if (frontAspect == "Bangla / English") DuoGreenDark else if (isDark) Color.White else DuoSlate,
                                textAlign = TextAlign.Center,
                                lineHeight = 38.sp
                            )
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                        ) {
                            // Prompt Value summarized above
                            Text(
                                text = frontValue,
                                fontSize = 14.sp,
                                color = DuoGray,
                                textAlign = TextAlign.Center
                            )

                            // Expected answer in large bold green
                            Text(
                                text = backValue,
                                fontSize = 34.sp,
                                fontWeight = FontWeight.Black,
                                color = DuoGreen,
                                textAlign = TextAlign.Center
                            )

                            Divider(color = if (isDark) DuoDarkBorder else DuoLightGray, modifier = Modifier.padding(vertical = 4.dp))

                            // Show the complete Verb Information board for reference
                            VerbDetailsBoard(vocab = verb, isDark = isDark, onSpeak = onSpeak)
                        }
                    }
                }
            }

            // Action buttons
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
                                .testTag("verb_skip_meaning_btn")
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
                                .testTag("verb_reveal_answer_btn")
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
                                .testTag("verb_self_grade_confused")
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
                                .weight(1f)
                                .height(50.dp)
                                .shadow(2.dp, RoundedCornerShape(14.dp))
                                .testTag("verb_self_grade_easy")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.Check, "Got It!", tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Got It!",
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
fun VerbTypedRecallCard(
    verb: VocabularyEntity,
    frontAspect: String,
    backAspect: String,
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
    val verbInfo = remember(verb) { VerbHelper.getVerbInfo(verb) }
    val frontValue = remember(verb, frontAspect) { getVerbFieldValue(verb, frontAspect) }
    val backValue = remember(verb, backAspect) { getVerbFieldValue(verb, backAspect) }

    val shakeOffset = remember { Animatable(0f) }
    val successScale = remember { Animatable(1f) }
    val coroutineScope = rememberCoroutineScope()

    val runCheck = {
        if (typedText.trim().isNotEmpty() && !hasChecked) {
            focusManager.clearFocus()
            val u = typedText.trim().lowercase().replace("\\s+".toRegex(), " ")
            val t = backValue.trim().lowercase().replace("\\s+".toRegex(), " ")
            val isMatch = (u == t) || (cleanStringInput(typedText) == cleanStringInput(backValue))
            
            isCorrect = isMatch
            onCorrectAnswer(isMatch)
            hasChecked = true

            if (isMatch) {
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
            .testTag("verb_typed_recall_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header
            Text(
                text = if (!hasChecked) "SPELL MANUALLY" else "ACCURACY CONFIRMED",
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                color = DuoGray,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(top = 8.dp)
            )

            // Direct Indicators
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(DuoBlue.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "From: $frontAspect",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DuoBlueDark
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(DuoOrange.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Type To: $backAspect",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DuoOrangeDark
                    )
                }
            }

            // Word content scroll zone
            Box(
                modifier = Modifier
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = frontValue,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        color = if (frontAspect == "Bangla / English") DuoGreenDark else if (isDark) Color.White else DuoSlate,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )

                    if (!hasChecked) {
                        OutlinedTextField(
                            value = typedText,
                            onValueChange = { typedText = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("verb_typed_input_field"),
                            placeholder = { Text("Type the correct conjugation form...") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { runCheck() }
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
                        // Compare layouts
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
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
                                        text = "Your Spell Input:",
                                        fontSize = 11.sp,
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
                            
                            // Results alerts panel
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (isCorrect) DuoGreen.copy(alpha = 0.12f) else DuoRed.copy(alpha = 0.12f))
                                    .padding(12.dp)
                            ) {
                                Icon(
                                    imageVector = if (isCorrect) Icons.Default.CheckCircle else Icons.Default.Warning,
                                    contentDescription = "Match accuracy symbol",
                                    tint = if (isCorrect) DuoGreen else DuoRed,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (isCorrect) "Richtig! Outstanding spell!" else "Spelling correction needed:",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        color = if (isCorrect) DuoGreenDark else DuoRedDark
                                    )
                                    Text(
                                        text = "Target Answer: $backValue",
                                        fontSize = 13.sp,
                                        color = if (isDark) DuoDarkText else DuoSlate,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Divider(color = if (isDark) DuoDarkBorder else DuoLightGray, modifier = Modifier.padding(vertical = 4.dp))

                            // Reference card
                            VerbDetailsBoard(vocab = verb, isDark = isDark, onSpeak = onSpeak)
                        }
                    }
                }
            }

            // Button controls bottom layout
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
                                onCorrectAnswer(false)
                                onNext()
                            },
                            border = BorderStroke(2.dp, if (isDark) DuoDarkBorder else DuoGreen),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = if (isDark) Color.Transparent else Color(0x1F58CC02), contentColor = if (isDark) DuoGray else DuoGreen),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("verb_skip_typed_btn")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.SkipNext, contentDescription = "Skip", modifier = Modifier.size(20.dp), tint = DuoGray)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Skip", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }

                        Button(
                            onClick = { runCheck() },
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
                                .testTag("verb_typed_check_btn")
                        ) {
                            Text(
                                text = "Check Answer",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = Color.White
                            )
                        }
                    }
                } else {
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
                            .testTag("verb_typed_next_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "Next Verb",
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                fontSize = 16.sp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowRight,
                                contentDescription = "Next verb",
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
fun VerbDetailsBoard(vocab: VocabularyEntity, isDark: Boolean, onSpeak: ((String) -> Unit)? = null) {
    val info = remember(vocab) { VerbHelper.getVerbInfo(vocab) }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) DuoDarkSurface else DuoSoftGray
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "VERB CONJUGATION REVISION",
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                color = DuoGray,
                letterSpacing = 0.5.sp
            )

            // Rows
            VerbRevisionRow("Infinitive (Verb)", info.infinitive, isDark, onPlayClick = onSpeak?.let { { it(info.infinitive) } })
            VerbRevisionRow("Präteritum", info.praeteritum, isDark, onPlayClick = onSpeak?.let { { it(info.praeteritum) } })
            VerbRevisionRow("Perfekt", info.perfekt, isDark, onPlayClick = onSpeak?.let { { it(info.perfekt) } })
            VerbRevisionRow("English Meaning", info.englishMeaning, isDark)
            VerbRevisionRow("Bangla Meaning", info.banglaMeaning, isDark)

            if (vocab.exampleSentence.isNotEmpty()) {
                Divider(color = if (isDark) DuoDarkBorder else DuoLightGray, modifier = Modifier.padding(vertical = 4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Example Usage:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DuoGray
                    )
                    Text(
                        text = vocab.exampleSentence,
                        fontSize = 13.sp,
                        color = if (isDark) DuoDarkText else DuoSlate,
                        fontWeight = FontWeight.Medium
                    )
                    if (vocab.exampleTranslation.isNotEmpty()) {
                        Text(
                            text = vocab.exampleTranslation,
                            fontSize = 11.sp,
                            color = DuoGray
                        )
                    } else if (vocab.exampleTranslationBangla.isNotEmpty()) {
                        Text(
                            text = vocab.exampleTranslationBangla,
                            fontSize = 11.sp,
                            color = DuoGray
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VerbRevisionRow(label: String, value: String, isDark: Boolean, onPlayClick: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = DuoGray,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.weight(1.5f, fill = false)
        ) {
            Text(
                text = value.ifEmpty { "N/A" },
                fontSize = 13.sp,
                color = if (isDark) DuoDarkText else DuoSlate,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (onPlayClick != null && value.isNotEmpty() && value != "N/A") {
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = onPlayClick,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.VolumeUp,
                        contentDescription = "Speak Verb Form",
                        tint = DuoBlue,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

// Extraction utility mapping to strings
fun getVerbFieldValue(vocab: VocabularyEntity, aspect: String): String {
    val verbInfo = VerbHelper.getVerbInfo(vocab)
    return when (aspect) {
        "Bangla / English" -> "${vocab.banglaMeaning} / ${vocab.englishMeaning}"
        "Verb" -> verbInfo.infinitive
        "Präteritum" -> verbInfo.praeteritum
        "Perfekt" -> verbInfo.perfekt
        else -> ""
    }
}

// Spacing & symbol-insensitive spelling cleaner
fun cleanStringInput(str: String): String {
    return str.lowercase()
        .replace("ß", "ss")
        .replace("ä", "ae")
        .replace("ö", "oe")
        .replace("ü", "ue")
        .replace("[-,./|?()!]".toRegex(), " ")
        .replace("\\s+".toRegex(), " ")
        .trim()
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

@Composable
fun VerbGrammarFilterDialog(
    currentFilter: String,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit,
    isDark: Boolean
) {
    var tempFilter by remember { mutableStateOf(currentFilter) }
    val filters = listOf(
        "ALL" to "🌐 All",
        "Akk" to "# Akk",
        "Dat" to "# Dat",
        "Ref" to "# Ref",
        "Gen" to "# Gen",
        "Akk+Dat" to "# Akk+Dat",
        "Trennbar" to "# Trennbar",
        "Irregular" to "# Irregular"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = if (isDark) DuoDarkCard else DuoSoftGray,
        modifier = Modifier.dialogFadeScale().padding(16.dp),
        title = {
            Text(
                text = "Verb Grammar Filter",
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                color = if (isDark) Color.White else DuoSlate
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filters.forEach { (key, label) ->
                    val isSelected = tempFilter == key
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) {
                                    DuoOrange.copy(alpha = 0.15f)
                                } else {
                                    Color.Transparent
                                }
                            )
                            .border(
                                width = 1.5.dp,
                                color = if (isSelected) DuoOrange else Color.Transparent,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { tempFilter = key }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (isSelected) DuoOrangeDark else (if (isDark) DuoDarkText else DuoSlate),
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = DuoOrange,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "Cancel",
                    fontWeight = FontWeight.Bold,
                    color = DuoGray
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(tempFilter) },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DuoOrange,
                    contentColor = Color.White
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 2.dp,
                    pressedElevation = 0.dp
                ),
                modifier = Modifier
                    .border(
                        width = 1.dp,
                        color = DuoOrangeDark,
                        shape = RoundedCornerShape(12.dp)
                    )
            ) {
                Text(
                    text = "Apply",
                    fontWeight = FontWeight.Black
                )
            }
        }
    )
}
