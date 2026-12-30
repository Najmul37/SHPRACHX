package com.example.view

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.VocabularyEntity
import com.example.data.database.buildArchivedCategorySets
import com.example.ui.theme.*

enum class SmartFolderStep {
    LEVEL_SELECT,
    SET_SELECT,
    RANGE_SELECT
}

data class SmartLevelFolder(
    val level: String,
    val wordCount: Int,
    val setCount: Int
)

data class SmartVocabSetFolder(
    val level: String,
    val category: String,
    val setNumber: Int,
    val words: List<VocabularyEntity>
) {
    val key: String get() = "${level}_${category}_$setNumber"
    val displayName: String get() = "$category Set $setNumber"
}

data class QuickRangeOption(
    val key: String,
    val label: String,
    val start: Int,
    val end: Int
)

data class RangeValidationResult(
    val start: Int?,
    val end: Int?,
    val selectedCount: Int,
    val errorMessage: String?,
    val rangeParam: String?
) {
    val isValid: Boolean get() = errorMessage == null && rangeParam != null && selectedCount > 0
}

object SmartFolderEngine {
    val SUPPORTED_LEVELS = listOf("A1", "A2", "B1", "B2", "C1")
    val SUPPORTED_CATEGORIES = listOf("Noun", "Verb", "Adjective", "Others")

    private val PRESET_BOUNDS = listOf(
        1 to 20,
        20 to 40,
        40 to 60,
        60 to 80,
        80 to 100
    )

    fun buildLevelFolders(allVocab: List<VocabularyEntity>): List<SmartLevelFolder> {
        val archived = allVocab.filter { it.isArchived && !it.isDeleted }
        return SUPPORTED_LEVELS.mapNotNull { lvl ->
            val wordCount = archived.count { it.cefrLevel.equals(lvl, ignoreCase = true) }
            if (wordCount == 0) {
                null
            } else {
                val sets = buildSetFoldersForLevel(archived, lvl)
                SmartLevelFolder(
                    level = lvl,
                    wordCount = wordCount,
                    setCount = sets.size
                )
            }
        }
    }

    fun buildSetFoldersForLevel(
        allVocab: List<VocabularyEntity>,
        level: String
    ): List<SmartVocabSetFolder> {
        val result = mutableListOf<SmartVocabSetFolder>()
        SUPPORTED_CATEGORIES.forEach { category ->
            val chunks = buildArchivedCategorySets(allVocab, level, category)
            chunks.forEachIndexed { idx, words ->
                if (words.isNotEmpty()) {
                    result.add(
                        SmartVocabSetFolder(
                            level = level.uppercase(),
                            category = category,
                            setNumber = idx + 1,
                            words = words
                        )
                    )
                }
            }
        }
        return result
    }

    fun buildQuickRangeOptions(setSize: Int): List<QuickRangeOption> {
        if (setSize <= 0) return emptyList()
        val options = mutableListOf(
            QuickRangeOption(
                key = "ALL",
                label = "ALL",
                start = 1,
                end = setSize
            )
        )
        PRESET_BOUNDS.forEach { (start, end) ->
            if (start >= 1 && end <= setSize) {
                options.add(
                    QuickRangeOption(
                        key = "$start-$end",
                        label = "$start–$end",
                        start = start,
                        end = end
                    )
                )
            }
        }
        return options
    }

    fun validateRangeBounds(
        fromText: String,
        toText: String,
        setSize: Int,
        isAllPresetSelected: Boolean
    ): RangeValidationResult {
        if (setSize <= 0) {
            return RangeValidationResult(
                start = null,
                end = null,
                selectedCount = 0,
                errorMessage = "This set currently has no active words.",
                rangeParam = null
            )
        }
        val cleanFrom = fromText.trim()
        val cleanTo = toText.trim()
        if (cleanFrom.isEmpty() || cleanTo.isEmpty()) {
            return RangeValidationResult(
                start = null,
                end = null,
                selectedCount = 0,
                errorMessage = "Enter both From and To numbers.",
                rangeParam = null
            )
        }
        val start = cleanFrom.toIntOrNull()
        val end = cleanTo.toIntOrNull()
        if (start == null || end == null) {
            return RangeValidationResult(
                start = null,
                end = null,
                selectedCount = 0,
                errorMessage = "Please enter valid numbers.",
                rangeParam = null
            )
        }
        if (start < 1) {
            return RangeValidationResult(
                start = start,
                end = end,
                selectedCount = 0,
                errorMessage = "Start must be at least 1.",
                rangeParam = null
            )
        }
        if (end > setSize) {
            return RangeValidationResult(
                start = start,
                end = end,
                selectedCount = 0,
                errorMessage = "End cannot exceed set size ($setSize).",
                rangeParam = null
            )
        }
        if (start > end) {
            return RangeValidationResult(
                start = start,
                end = end,
                selectedCount = 0,
                errorMessage = "Start cannot be greater than End.",
                rangeParam = null
            )
        }

        val count = end - start + 1
        val param = if (isAllPresetSelected && start == 1 && end == setSize) {
            "ALL"
        } else {
            "$start-$end"
        }
        return RangeValidationResult(
            start = start,
            end = end,
            selectedCount = count,
            errorMessage = null,
            rangeParam = param
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartCustomPracticeBrowser(
    allVocab: List<VocabularyEntity>,
    isDark: Boolean,
    onCloseBrowser: () -> Unit,
    onStartPractice: (level: String, category: String, setNumber: Int, rangeText: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var step by remember { mutableStateOf(SmartFolderStep.LEVEL_SELECT) }
    var selectedLevel by remember { mutableStateOf<String?>(null) }
    var selectedSetCategory by remember { mutableStateOf<String?>(null) }
    var selectedSetNumber by remember { mutableStateOf<Int?>(null) }

    var fromInput by remember { mutableStateOf("1") }
    var toInput by remember { mutableStateOf("1") }
    var isAllPresetSelected by remember { mutableStateOf(true) }

    val levelFolders = remember(allVocab) {
        SmartFolderEngine.buildLevelFolders(allVocab)
    }

    val currentLevelSets = remember(allVocab, selectedLevel) {
        val lvl = selectedLevel
        if (lvl != null) SmartFolderEngine.buildSetFoldersForLevel(allVocab, lvl) else emptyList()
    }

    val selectedSet = remember(currentLevelSets, selectedSetCategory, selectedSetNumber) {
        val cat = selectedSetCategory
        val num = selectedSetNumber
        if (cat != null && num != null) {
            currentLevelSets.firstOrNull { it.category == cat && it.setNumber == num }
        } else {
            null
        }
    }

    val currentSetSize = selectedSet?.words?.size ?: 0

    // Keep "ALL" synchronized dynamically if words are archived/deleted while viewing range
    LaunchedEffect(selectedSet?.key, currentSetSize, isAllPresetSelected) {
        if (selectedSet != null && isAllPresetSelected && currentSetSize > 0) {
            fromInput = "1"
            toInput = currentSetSize.toString()
        }
    }

    fun navigateBackOneStep() {
        when (step) {
            SmartFolderStep.RANGE_SELECT -> {
                step = SmartFolderStep.SET_SELECT
            }
            SmartFolderStep.SET_SELECT -> {
                selectedSetCategory = null
                selectedSetNumber = null
                step = SmartFolderStep.LEVEL_SELECT
            }
            SmartFolderStep.LEVEL_SELECT -> {
                onCloseBrowser()
            }
        }
    }

    BackHandler {
        navigateBackOneStep()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            // Compact Top Navigation Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { navigateBackOneStep() },
                    modifier = Modifier.testTag("smart_folder_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = if (isDark) DuoDarkText else DuoSlate
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Smart Custom Practice",
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp,
                        color = if (isDark) Color.White else DuoSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when (step) {
                            SmartFolderStep.LEVEL_SELECT -> "Select a CEFR level folder"
                            SmartFolderStep.SET_SELECT -> "Select a learned vocabulary set"
                            SmartFolderStep.RANGE_SELECT -> "Choose practice range"
                        },
                        fontSize = 11.sp,
                        color = DuoGray
                    )
                }
            }

            // Breadcrumb Trail
            val breadcrumbText = buildString {
                append("Learned Vocabulary")
                val lvl = selectedLevel
                if (lvl != null && step != SmartFolderStep.LEVEL_SELECT) {
                    append(" / $lvl")
                }
                if (selectedSet != null && step == SmartFolderStep.RANGE_SELECT) {
                    append(" / ${selectedSet.displayName}")
                }
            }
            Surface(
                color = if (isDark) DuoDarkCard else DuoSoftGray,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (isDark) DuoDarkBorder else DuoLightGray),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .testTag("smart_folder_breadcrumb")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = null,
                        tint = DuoGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = breadcrumbText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) DuoDarkText else DuoSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                },
                label = "SmartFolderBrowserStep",
                modifier = Modifier.weight(1f)
            ) { currentStep ->
                when (currentStep) {
                    SmartFolderStep.LEVEL_SELECT -> {
                        if (levelFolders.isEmpty()) {
                            EmptyFolderStateCard(
                                title = "No Learned Folders Yet",
                                subtitle = "Archive words in Learn or Revision to build Level folders.",
                                isDark = isDark
                            )
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 148.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("smart_folder_level_grid"),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 20.dp)
                            ) {
                                items(levelFolders, key = { it.level }) { folder ->
                                    val accent = levelFolderAccent(folder.level)
                                    Surface(
                                        color = if (isDark) DuoDarkCard else DuoSoftGray,
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.5.dp, if (isDark) DuoDarkBorder else DuoLightGray),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                if (selectedLevel != folder.level) {
                                                    selectedSetCategory = null
                                                    selectedSetNumber = null
                                                    fromInput = "1"
                                                    toInput = "1"
                                                    isAllPresetSelected = true
                                                }
                                                selectedLevel = folder.level
                                                step = SmartFolderStep.SET_SELECT
                                            }
                                            .testTag("smart_folder_level_${folder.level}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .background(accent.copy(alpha = 0.16f), RoundedCornerShape(10.dp)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Folder,
                                                        contentDescription = "${folder.level} folder",
                                                        tint = accent,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                }
                                                Icon(
                                                    imageVector = Icons.Default.ChevronRight,
                                                    contentDescription = null,
                                                    tint = DuoGray,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = folder.level,
                                                    fontSize = 18.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = if (isDark) Color.White else DuoSlate
                                                )
                                                Text(
                                                    text = "${folder.wordCount} ${if (folder.wordCount == 1) "word" else "words"} • ${folder.setCount} ${if (folder.setCount == 1) "set" else "sets"}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = DuoGray,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SmartFolderStep.SET_SELECT -> {
                        if (currentLevelSets.isEmpty()) {
                            EmptyFolderStateCard(
                                title = "No Sets in ${selectedLevel.orEmpty()}",
                                subtitle = "This level folder has no active learned vocabulary sets.",
                                isDark = isDark
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("smart_folder_set_list"),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 20.dp)
                            ) {
                                items(currentLevelSets, key = { it.key }) { setFolder ->
                                    val accent = categoryFolderAccent(setFolder.category)
                                    Surface(
                                        color = if (isDark) DuoDarkCard else DuoSoftGray,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.2.dp, if (isDark) DuoDarkBorder else DuoLightGray),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                val isDifferentSet =
                                                    selectedSetCategory != setFolder.category ||
                                                        selectedSetNumber != setFolder.setNumber
                                                if (isDifferentSet) {
                                                    fromInput = "1"
                                                    toInput = setFolder.words.size.toString()
                                                    isAllPresetSelected = true
                                                }
                                                selectedSetCategory = setFolder.category
                                                selectedSetNumber = setFolder.setNumber
                                                step = SmartFolderStep.RANGE_SELECT
                                            }
                                            .testTag("smart_folder_set_${setFolder.category}_${setFolder.setNumber}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 60.dp)
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .background(accent.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Folder,
                                                    contentDescription = setFolder.displayName,
                                                    tint = accent,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = setFolder.displayName,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = if (isDark) Color.White else DuoSlate,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${setFolder.words.size} ${if (setFolder.words.size == 1) "word" else "words"} • ${setFolder.category}",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = DuoGray
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.Default.ChevronRight,
                                                contentDescription = "Open ${setFolder.displayName}",
                                                tint = DuoGray,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SmartFolderStep.RANGE_SELECT -> {
                        val activeSet = selectedSet
                        if (activeSet == null) {
                            EmptyFolderStateCard(
                                title = "Set Unavailable",
                                subtitle = "This vocabulary set is no longer available.",
                                isDark = isDark
                            )
                        } else {
                            val quickOptions = remember(activeSet.words.size) {
                                SmartFolderEngine.buildQuickRangeOptions(activeSet.words.size)
                            }
                            val validation = remember(
                                fromInput,
                                toInput,
                                activeSet.words.size,
                                isAllPresetSelected
                            ) {
                                SmartFolderEngine.validateRangeBounds(
                                    fromText = fromInput,
                                    toText = toInput,
                                    setSize = activeSet.words.size,
                                    isAllPresetSelected = isAllPresetSelected
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(bottom = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Selected Folder Info
                                Surface(
                                    color = if (isDark) DuoDarkCard else DuoSoftGray,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.2.dp, if (isDark) DuoDarkBorder else DuoLightGray),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Selected folder: ${activeSet.level} → ${activeSet.displayName}",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (isDark) Color.White else DuoSlate,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Available words: ${activeSet.words.size} • Category: ${activeSet.category}",
                                                fontSize = 11.sp,
                                                color = DuoGray
                                            )
                                        }
                                    }
                                }

                                // Quick Selection Section
                                Surface(
                                    color = if (isDark) DuoDarkCard else DuoSoftGray,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.2.dp, if (isDark) DuoDarkBorder else DuoLightGray),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "QUICK SELECTION",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black,
                                            color = DuoGray,
                                            letterSpacing = 0.6.sp
                                        )

                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            quickOptions.forEach { option ->
                                                val selected = if (option.key == "ALL") {
                                                    isAllPresetSelected &&
                                                        fromInput == "1" &&
                                                        toInput == activeSet.words.size.toString()
                                                } else {
                                                    !isAllPresetSelected &&
                                                        fromInput == option.start.toString() &&
                                                        toInput == option.end.toString()
                                                }
                                                QuickRangeChip(
                                                    label = option.label,
                                                    isSelected = selected,
                                                    isDark = isDark,
                                                    onClick = {
                                                        fromInput = option.start.toString()
                                                        toInput = option.end.toString()
                                                        isAllPresetSelected = (option.key == "ALL")
                                                    },
                                                    modifier = Modifier.testTag("smart_range_chip_${option.key}")
                                                )
                                            }
                                        }

                                        HorizontalDivider(
                                            color = if (isDark) DuoDarkBorder else DuoLightGray.copy(alpha = 0.6f)
                                        )

                                        Text(
                                            text = "CUSTOM RANGE",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black,
                                            color = DuoGray,
                                            letterSpacing = 0.6.sp
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = fromInput,
                                                onValueChange = { raw ->
                                                    fromInput = raw.filter { it.isDigit() }
                                                    isAllPresetSelected = false
                                                },
                                                label = { Text("From") },
                                                placeholder = { Text("1") },
                                                singleLine = true,
                                                isError = validation.errorMessage != null,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("smart_range_from_input")
                                            )
                                            OutlinedTextField(
                                                value = toInput,
                                                onValueChange = { raw ->
                                                    toInput = raw.filter { it.isDigit() }
                                                    isAllPresetSelected = false
                                                },
                                                label = { Text("To") },
                                                placeholder = { Text("${activeSet.words.size}") },
                                                singleLine = true,
                                                isError = validation.errorMessage != null,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("smart_range_to_input")
                                            )
                                        }

                                        if (validation.errorMessage != null) {
                                            Text(
                                                text = validation.errorMessage,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = DuoRed,
                                                modifier = Modifier.testTag("smart_range_error_text")
                                            )
                                        }
                                    }
                                }

                                // Selection Summary Card
                                Surface(
                                    color = if (validation.isValid) {
                                        DuoGreen.copy(alpha = if (isDark) 0.14f else 0.10f)
                                    } else {
                                        if (isDark) DuoDarkCard else DuoSoftGray
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (validation.isValid) DuoGreen.copy(alpha = 0.45f)
                                        else (if (isDark) DuoDarkBorder else DuoLightGray)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("smart_range_summary_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = "${activeSet.level} / ${activeSet.displayName}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Black,
                                            color = if (isDark) Color.White else DuoSlate
                                        )
                                        val rangeLine = if (validation.isValid) {
                                            "Words ${validation.start}–${validation.end}"
                                        } else {
                                            "Select a valid range (1–${activeSet.words.size})"
                                        }
                                        Text(
                                            text = rangeLine,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = DuoGray
                                        )
                                        Text(
                                            text = if (validation.isValid) {
                                                "${validation.selectedCount} ${if (validation.selectedCount == 1) "word" else "words"} selected"
                                            } else {
                                                "0 words selected"
                                            },
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Black,
                                            color = if (validation.isValid) DuoGreenDark else DuoRed,
                                            modifier = Modifier.testTag("smart_range_selected_count")
                                        )
                                    }
                                }

                                // Primary Start Practice Button
                                Button(
                                    enabled = validation.isValid,
                                    onClick = {
                                        val param = validation.rangeParam ?: return@Button
                                        onStartPractice(
                                            activeSet.level,
                                            activeSet.category,
                                            activeSet.setNumber,
                                            param
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = DuoGreen,
                                        disabledContainerColor = if (isDark) DuoDarkBorder else DuoLightGray
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 50.dp)
                                        .testTag("smart_folder_start_practice_btn")
                                ) {
                                    Text(
                                        text = "Start Practice",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "Start Practice",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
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
private fun QuickRangeChip(
    label: String,
    isSelected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (isSelected) DuoGreen.copy(alpha = if (isDark) 0.24f else 0.16f)
        else (if (isDark) DuoDarkSurface else Color.White),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) DuoGreen else (if (isDark) DuoDarkBorder else DuoLightGray)
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold,
                color = if (isSelected) {
                    if (isDark) Color(0xFF4ADE80) else DuoGreenDark
                } else {
                    if (isDark) DuoDarkText else DuoSlate
                }
            )
        }
    }
}

@Composable
private fun EmptyFolderStateCard(
    title: String,
    subtitle: String,
    isDark: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(DuoGray.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.FolderOff,
                    contentDescription = null,
                    tint = DuoGray,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                color = if (isDark) Color.White else DuoSlate
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = DuoGray
            )
        }
    }
}

@Composable
private fun levelFolderAccent(level: String): Color = when (level.uppercase()) {
    "A1" -> DuoGreen
    "A2" -> DuoBlue
    "B1" -> DuoOrange
    "B2" -> DuoYellowDark
    else -> DuoRed
}

@Composable
private fun categoryFolderAccent(category: String): Color = when (category) {
    "Noun" -> DuoBlue
    "Verb" -> DuoOrange
    "Adjective" -> DuoYellowDark
    else -> DuoRed
}
