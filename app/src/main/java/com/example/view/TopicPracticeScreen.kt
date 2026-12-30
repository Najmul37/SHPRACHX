package com.example.view

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.ThemaEntity
import com.example.data.database.VocabularyEntity
import com.example.data.database.formatSerialNumber
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TopicPracticeScreen(
    viewModel: GermanLingoViewModel,
    modifier: Modifier = Modifier
) {
    val allVocab by viewModel.allVocabulary.collectAsState()
    val allThemas by viewModel.allThemas.collectAsState()
    val allVocabThemaLinks by viewModel.allVocabThemaLinks.collectAsState()
    val isDark = LocalThemeIsDark.current

    var phase by remember { mutableStateOf("SETUP") } // SETUP, CREATE_THEMA, ACTIVE_SESSION, SUMMARY
    var selectedLevel by remember { mutableStateOf("A1") }
    var selectedThemaId by remember { mutableStateOf<String?>(null) }
    var pendingCreatedThemaId by remember { mutableStateOf<String?>(null) }
    var createThemaSuccessMessage by remember { mutableStateOf<String?>(null) }

    // Per-word-type practice option configurations
    var nounModes by remember { mutableStateOf(setOf("ARTICLE", "MEANING")) }
    var verbConfig by remember { mutableStateOf(TopicVerbConfig()) }
    var adjectiveConfig by remember { mutableStateOf(TopicAdjectiveConfig()) }
    var otherSubtypeModes by remember { mutableStateOf<Map<String, Set<String>>>(emptyMap()) }
    var isShuffle by remember { mutableStateOf(false) }

    // Safe Thema deletion dialog state
    var themaToDelete by remember { mutableStateOf<ThemaEntity?>(null) }

    // Active session state
    var sessionQueue by remember { mutableStateOf<List<TopicQuestionItem>>(emptyList()) }
    var originalSessionCount by remember { mutableStateOf(0) }
    var currentIndex by remember { mutableStateOf(0) }
    var correctCount by remember { mutableStateOf(0) }
    val wrongAnswerIds = remember { mutableStateListOf<Int>() }

    // Themen strictly filtered to selectedLevel with > 0 non-deleted words
    val validThemas = remember(allThemas, allVocab, allVocabThemaLinks, selectedLevel) {
        TopicPracticeEngine.getValidThemasForLevel(allThemas, allVocab, selectedLevel, allVocabThemaLinks)
    }

    // Keep selectedThemaId valid if Themen change or level switches, prioritizing newly created Thema
    LaunchedEffect(validThemas, pendingCreatedThemaId) {
        val pendingId = pendingCreatedThemaId
        if (pendingId != null && validThemas.any { it.thema.themaId == pendingId }) {
            selectedThemaId = pendingId
            pendingCreatedThemaId = null
        } else {
            val currentValid = validThemas.any { it.thema.themaId == selectedThemaId }
            if (!currentValid) {
                selectedThemaId = validThemas.firstOrNull()?.thema?.themaId
            }
        }
    }

    val selectedThemaEntry = remember(validThemas, selectedThemaId) {
        validThemas.firstOrNull { it.thema.themaId == selectedThemaId }
    }

    val themaWords = remember(allVocab, allVocabThemaLinks, selectedLevel, selectedThemaId) {
        TopicPracticeEngine.filterTopicWords(allVocab, selectedLevel, selectedThemaId.orEmpty(), allVocabThemaLinks)
    }

    // Detect present word types dynamically
    val nouns = remember(themaWords) { themaWords.filter { it.partOfSpeech.equals("Noun", true) } }
    val verbs = remember(themaWords) { themaWords.filter { it.partOfSpeech.equals("Verb", true) } }
    val adjectives = remember(themaWords) { themaWords.filter { it.partOfSpeech.equals("Adjective", true) } }
    val otherSubtypes = remember(themaWords) { TopicPracticeEngine.getPresentOtherSubtypes(themaWords) }

    // Initialize default "MEANING" mode for newly detected Other subtypes
    LaunchedEffect(selectedThemaId, otherSubtypes) {
        val updated = otherSubtypeModes.toMutableMap()
        otherSubtypes.forEach { subtype ->
            if (!updated.containsKey(subtype)) {
                updated[subtype] = setOf("MEANING")
            }
        }
        otherSubtypeModes = updated
    }

    val previewQueue = remember(
        themaWords,
        nounModes,
        verbConfig,
        adjectiveConfig,
        otherSubtypeModes
    ) {
        TopicPracticeEngine.buildTopicQuestionQueue(
            themaWords = themaWords,
            nounModes = nounModes,
            verbConfig = verbConfig,
            adjectiveConfig = adjectiveConfig,
            otherSubtypeModes = otherSubtypeModes,
            isShuffle = false
        )
    }

    fun startSession(customQueue: List<TopicQuestionItem>? = null) {
        val built = customQueue ?: TopicPracticeEngine.buildTopicQuestionQueue(
            themaWords = themaWords,
            nounModes = nounModes,
            verbConfig = verbConfig,
            adjectiveConfig = adjectiveConfig,
            otherSubtypeModes = otherSubtypeModes,
            isShuffle = isShuffle
        )
        if (built.isEmpty()) return
        sessionQueue = built
        originalSessionCount = built.size
        currentIndex = 0
        correctCount = 0
        wrongAnswerIds.clear()
        phase = "ACTIVE_SESSION"
    }

    BackHandler {
        when (phase) {
            "ACTIVE_SESSION", "SUMMARY", "CREATE_THEMA" -> phase = "SETUP"
            else -> viewModel.setScreen("practice")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (isDark) DuoDarkBg else DuoNaturalBg)
            .padding(horizontal = 16.dp)
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        when (phase) {
                            "ACTIVE_SESSION", "SUMMARY", "CREATE_THEMA" -> phase = "SETUP"
                            else -> viewModel.setScreen("practice")
                        }
                    },
                    modifier = Modifier.testTag("topic_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = if (isDark) DuoDarkText else DuoSlate
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                    Text(
                        text = if (phase == "CREATE_THEMA") "Create New Thema" else "Topic Practice",
                        fontWeight = FontWeight.Black,
                        fontSize = 20.sp,
                        color = DuoGreenDark
                    )
                    val subtitle = when {
                        phase == "CREATE_THEMA" ->
                            "Level $selectedLevel • Group unassigned words into a Thema"
                        selectedThemaEntry != null && phase != "SETUP" ->
                            "${selectedThemaEntry.thema.cefrLevel} • Thema ${formatSerialNumber(selectedThemaEntry.thema.themaNumber)}: ${selectedThemaEntry.thema.themaName}"
                        else -> "Practice mixed word types grouped by Level & Thema"
                    }
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = DuoGray,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        AnimatedContent(
            targetState = phase,
            label = "TopicPracticePhase",
            modifier = Modifier.weight(1f)
        ) { currentPhase ->
            when (currentPhase) {
                "SETUP" -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Step 1: Select Level
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.5.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(18.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "1. SELECT CEFR LEVEL",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    color = DuoGray
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    MixImportParser.SUPPORTED_LEVELS.forEach { lvl ->
                                        val isSelected = selectedLevel.equals(lvl, true)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isSelected) DuoGreen else (if (isDark) DuoDarkSurface else Color.White))
                                                .border(
                                                    1.5.dp,
                                                    if (isSelected) DuoGreenDark else (if (isDark) DuoDarkBorder else DuoLightGray),
                                                    RoundedCornerShape(10.dp)
                                                )
                                                .clickable {
                                                    selectedLevel = lvl
                                                    createThemaSuccessMessage = null
                                                    pendingCreatedThemaId = null
                                                }
                                                .padding(vertical = 8.dp)
                                                .testTag("topic_level_chip_$lvl"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = lvl,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (isSelected) Color.White else (if (isDark) DuoDarkText else DuoSlate)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Step 2: Select Thema (Strict per-level list)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.5.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(18.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "2. SELECT THEMA ($selectedLevel ONLY)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    color = DuoGray
                                )
                                if (validThemas.isEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "No Themen found for Level $selectedLevel yet.",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDark) DuoDarkText else DuoSlate
                                        )
                                        Text(
                                            text = "Use Mix Import in Vocabulary Manager to create a Thema batch for $selectedLevel.",
                                            fontSize = 11.sp,
                                            color = DuoGray
                                        )
                                    }
                                } else {
                                    validThemas.forEach { entry ->
                                        val isSelected = selectedThemaId == entry.thema.themaId
                                        val numStr = formatSerialNumber(entry.thema.themaNumber)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    if (isSelected) DuoBlue.copy(alpha = 0.14f)
                                                    else (if (isDark) DuoDarkSurface else Color.White)
                                                )
                                                .border(
                                                    width = if (isSelected) 2.dp else 1.dp,
                                                    color = if (isSelected) DuoBlue else (if (isDark) DuoDarkBorder else DuoLightGray),
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                .clickable { selectedThemaId = entry.thema.themaId }
                                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                                .testTag("topic_thema_card_${entry.thema.cefrLevel}_$numStr"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Surface(
                                                    color = if (isSelected) DuoBlue else DuoGreen.copy(alpha = 0.16f),
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        text = "Thema $numStr",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Black,
                                                        color = if (isSelected) Color.White else DuoGreenDark,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column {
                                                    Text(
                                                        text = entry.thema.themaName,
                                                        fontWeight = FontWeight.Black,
                                                        fontSize = 14.sp,
                                                        color = if (isDark) Color.White else DuoSlate
                                                    )
                                                    Text(
                                                        text = "${entry.wordCount} words • ${entry.thema.cefrLevel}",
                                                        fontSize = 11.sp,
                                                        color = DuoGray
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = { themaToDelete = entry.thema },
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .testTag("delete_thema_btn_${entry.thema.cefrLevel}_$numStr")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = "Remove Thema grouping",
                                                    tint = DuoRed,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (createThemaSuccessMessage != null) {
                                    Surface(
                                        color = DuoGreen.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, DuoGreen.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("create_thema_success_banner")
                                    ) {
                                        Text(
                                            text = createThemaSuccessMessage ?: "",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = DuoGreenDark,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        createThemaSuccessMessage = null
                                        phase = "CREATE_THEMA"
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.5.dp, DuoGreen),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DuoGreenDark),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("topic_create_new_thema_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Create New Thema",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }

                        // Step 3: Dynamic Word-Type Practice Options (only types present in selected Thema)
                        if (selectedThemaEntry != null && themaWords.isNotEmpty()) {
                            Text(
                                text = "3. CONFIGURE PRACTICE OPTIONS (ONLY PRESENT WORD TYPES)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = DuoGray,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )

                            // A. Noun Options
                            if (nouns.isNotEmpty()) {
                                val articleEligibleCount = nouns.count { TopicPracticeEngine.hasNounArticle(it) }
                                TopicCategoryOptionCard(
                                    title = "Nouns (${nouns.size})",
                                    accentColor = DuoBlue,
                                    isDark = isDark,
                                    badgeText = if (nounModes.isEmpty()) "Off" else "${nounModes.size} mode(s)",
                                    testTag = "topic_type_card_noun"
                                ) {
                                    Text(
                                        text = "Reuse existing Noun Practice options:",
                                        fontSize = 11.sp,
                                        color = DuoGray
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        TopicModeToggleChip(
                                            label = "1. Article ($articleEligibleCount)",
                                            selected = "ARTICLE" in nounModes,
                                            enabled = articleEligibleCount > 0,
                                            accentColor = DuoBlue,
                                            isDark = isDark,
                                            testTag = "topic_noun_mode_article",
                                            onClick = {
                                                nounModes = toggleMode(nounModes, "ARTICLE")
                                            }
                                        )
                                        TopicModeToggleChip(
                                            label = "2. Meaning Recall",
                                            selected = "MEANING" in nounModes,
                                            accentColor = DuoOrange,
                                            isDark = isDark,
                                            testTag = "topic_noun_mode_meaning",
                                            onClick = {
                                                nounModes = toggleMode(nounModes, "MEANING")
                                            }
                                        )
                                        TopicModeToggleChip(
                                            label = "3. Typed Recall",
                                            selected = "TYPED" in nounModes,
                                            accentColor = DuoYellowDark,
                                            isDark = isDark,
                                            testTag = "topic_noun_mode_typed",
                                            onClick = {
                                                nounModes = toggleMode(nounModes, "TYPED")
                                            }
                                        )
                                    }
                                }
                            }

                            // B. Verb Options
                            if (verbs.isNotEmpty()) {
                                TopicCategoryOptionCard(
                                    title = "Verbs (${verbs.size})",
                                    accentColor = DuoOrange,
                                    isDark = isDark,
                                    badgeText = if (verbConfig.modes.isEmpty()) "Off" else "${verbConfig.modes.size} mode(s)",
                                    testTag = "topic_type_card_verb"
                                ) {
                                    AspectSelectionRow(
                                        title = "FRONT SIDE (Shown Prompt)",
                                        selectedAspect = verbConfig.frontAspect,
                                        onAspectSelected = { nextFront ->
                                            val adjustedBack = if (nextFront == verbConfig.backAspect) {
                                                listOf("Verb", "Bangla / English", "Präteritum", "Perfekt").first { it != nextFront }
                                            } else verbConfig.backAspect
                                            verbConfig = verbConfig.copy(frontAspect = nextFront, backAspect = adjustedBack)
                                        },
                                        isDark = isDark
                                    )
                                    AspectSelectionRow(
                                        title = "BACK SIDE (Expected Goal)",
                                        selectedAspect = verbConfig.backAspect,
                                        onAspectSelected = { nextBack ->
                                            verbConfig = verbConfig.copy(backAspect = nextBack)
                                        },
                                        excludeAspect = verbConfig.frontAspect,
                                        isDark = isDark
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        TopicModeToggleChip(
                                            label = "1. Meaning Recall",
                                            selected = "MEANING" in verbConfig.modes,
                                            accentColor = DuoBlue,
                                            isDark = isDark,
                                            testTag = "topic_verb_mode_meaning",
                                            onClick = {
                                                verbConfig = verbConfig.copy(modes = toggleMode(verbConfig.modes, "MEANING"))
                                            }
                                        )
                                        TopicModeToggleChip(
                                            label = "2. Typed Recall",
                                            selected = "TYPED" in verbConfig.modes,
                                            accentColor = DuoYellowDark,
                                            isDark = isDark,
                                            testTag = "topic_verb_mode_typed",
                                            onClick = {
                                                verbConfig = verbConfig.copy(modes = toggleMode(verbConfig.modes, "TYPED"))
                                            }
                                        )
                                    }
                                }
                            }

                            // C. Adjective Options
                            if (adjectives.isNotEmpty()) {
                                TopicCategoryOptionCard(
                                    title = "Adjectives (${adjectives.size})",
                                    accentColor = DuoYellowDark,
                                    isDark = isDark,
                                    badgeText = if (adjectiveConfig.modes.isEmpty()) "Off" else "${adjectiveConfig.modes.size} mode(s)",
                                    testTag = "topic_type_card_adjective"
                                ) {
                                    AdjectiveAspectSelectionRow(
                                        title = "FRONT SIDE (Shown Prompt)",
                                        selectedAspect = adjectiveConfig.frontAspect,
                                        onAspectSelected = { nextFront ->
                                            val adjustedBack = if (nextFront == adjectiveConfig.backAspect) {
                                                listOf("Positive", "Bangla / English", "Comparative", "Superlative").first { it != nextFront }
                                            } else adjectiveConfig.backAspect
                                            adjectiveConfig = adjectiveConfig.copy(frontAspect = nextFront, backAspect = adjustedBack)
                                        },
                                        isDark = isDark
                                    )
                                    AdjectiveAspectSelectionRow(
                                        title = "BACK SIDE (Expected Goal)",
                                        selectedAspect = adjectiveConfig.backAspect,
                                        onAspectSelected = { nextBack ->
                                            adjectiveConfig = adjectiveConfig.copy(backAspect = nextBack)
                                        },
                                        excludeAspect = adjectiveConfig.frontAspect,
                                        isDark = isDark
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        TopicModeToggleChip(
                                            label = "1. Meaning Recall",
                                            selected = "MEANING" in adjectiveConfig.modes,
                                            accentColor = DuoBlue,
                                            isDark = isDark,
                                            testTag = "topic_adj_mode_meaning",
                                            onClick = {
                                                adjectiveConfig = adjectiveConfig.copy(modes = toggleMode(adjectiveConfig.modes, "MEANING"))
                                            }
                                        )
                                        TopicModeToggleChip(
                                            label = "2. Typed Recall",
                                            selected = "TYPED" in adjectiveConfig.modes,
                                            accentColor = DuoYellowDark,
                                            isDark = isDark,
                                            testTag = "topic_adj_mode_typed",
                                            onClick = {
                                                adjectiveConfig = adjectiveConfig.copy(modes = toggleMode(adjectiveConfig.modes, "TYPED"))
                                            }
                                        )
                                    }
                                }
                            }

                            // D. Other Present Subtypes (Adverb, Conjunction, Preposition, Conjunction / Preposition, Other)
                            otherSubtypes.forEach { subtype ->
                                val subtypeCount = themaWords.count {
                                    it.partOfSpeech.trim().ifEmpty { "Other" }.equals(subtype, ignoreCase = true)
                                }
                                val currentModes = otherSubtypeModes[subtype] ?: setOf("MEANING")
                                val tagSafe = subtype.lowercase().replace(" ", "_").replace("/", "_")
                                TopicCategoryOptionCard(
                                    title = "$subtype ($subtypeCount)",
                                    accentColor = DuoRed,
                                    isDark = isDark,
                                    badgeText = if (currentModes.isEmpty()) "Off" else "${currentModes.size} mode(s)",
                                    testTag = "topic_type_card_$tagSafe"
                                ) {
                                    Text(
                                        text = "Reuse existing $subtype practice options:",
                                        fontSize = 11.sp,
                                        color = DuoGray
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        TopicModeToggleChip(
                                            label = "1. Meaning Recall",
                                            selected = "MEANING" in currentModes,
                                            accentColor = DuoBlue,
                                            isDark = isDark,
                                            testTag = "topic_${tagSafe}_mode_meaning",
                                            onClick = {
                                                otherSubtypeModes = otherSubtypeModes + (subtype to toggleMode(currentModes, "MEANING"))
                                            }
                                        )
                                        TopicModeToggleChip(
                                            label = "2. Typed Recall",
                                            selected = "TYPED" in currentModes,
                                            accentColor = DuoYellowDark,
                                            isDark = isDark,
                                            testTag = "topic_${tagSafe}_mode_typed",
                                            onClick = {
                                                otherSubtypeModes = otherSubtypeModes + (subtype to toggleMode(currentModes, "TYPED"))
                                            }
                                        )
                                    }
                                }
                            }

                            // Shuffle Toggle
                            Card(
                                colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.5.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(16.dp))
                                    .clickable { isShuffle = !isShuffle }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Shuffle",
                                            tint = if (isShuffle) DuoGreen else DuoGray
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = "Shuffle Topic Queue",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDark) DuoDarkText else DuoSlate
                                            )
                                            Text(
                                                text = "Mix word types & practice modes in random order",
                                                fontSize = 11.sp,
                                                color = DuoGray
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = isShuffle,
                                        onCheckedChange = { isShuffle = it },
                                        modifier = Modifier.testTag("topic_shuffle_switch")
                                    )
                                }
                            }

                            // Launch Session Button
                            Button(
                                enabled = previewQueue.isNotEmpty(),
                                onClick = { startSession() },
                                colors = ButtonDefaults.buttonColors(containerColor = DuoGreen),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("topic_start_btn")
                            ) {
                                Text(
                                    text = if (previewQueue.isEmpty()) {
                                        "Select at least one practice option"
                                    } else {
                                        "Start Topic Practice (${previewQueue.size} questions)"
                                    },
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                "CREATE_THEMA" -> {
                    CreateThemaFromVocabPane(
                        selectedLevel = selectedLevel,
                        allVocab = allVocab,
                        allThemas = allThemas,
                        allLinks = allVocabThemaLinks,
                        isDark = isDark,
                        onCreateThema = { level, name, ids, onResult ->
                            viewModel.createThemaFromExistingVocabulary(
                                level = level,
                                themaName = name,
                                selectedVocabIds = ids,
                                onCompleted = onResult
                            )
                        },
                        onThemaCreated = { res ->
                            val created = res.createdThema
                            if (created != null) {
                                pendingCreatedThemaId = created.themaId
                                selectedThemaId = created.themaId
                                createThemaSuccessMessage =
                                    "✓ Created ${created.cefrLevel} — Thema ${formatSerialNumber(created.themaNumber)}: ${created.themaName} (${res.assignedCount} words)"
                            }
                            phase = "SETUP"
                        },
                        onCancel = { phase = "SETUP" }
                    )
                }

                "ACTIVE_SESSION" -> {
                    val item = sessionQueue.getOrNull(currentIndex)
                    val liveVocab = if (item != null) {
                        themaWords.firstOrNull { it.id == item.vocabId && !it.isDeleted }
                    } else null

                    LaunchedEffect(item, liveVocab, currentIndex, sessionQueue.size) {
                        if (item == null || currentIndex >= sessionQueue.size) {
                            phase = "SUMMARY"
                        } else if (liveVocab == null) {
                            // Word was deleted or moved out of this Level+Thema dynamically; skip gracefully
                            if (currentIndex + 1 >= sessionQueue.size) {
                                phase = "SUMMARY"
                            } else {
                                currentIndex++
                            }
                        }
                    }

                    if (item != null && liveVocab != null) {
                        val progress = (currentIndex + 1).toFloat() / sessionQueue.size.coerceAtLeast(1).toFloat()
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Card ${currentIndex + 1} of ${sessionQueue.size} • ${item.wordType} (${item.mode})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = DuoGray
                                )
                                Text(
                                    text = "Score: $correctCount",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    color = DuoGreen
                                )
                            }

                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(CircleShape),
                                color = DuoGreen,
                                trackColor = if (isDark) DuoDarkBorder else DuoLightGray
                            )

                            val onAnswer: (Boolean) -> Unit = { wasCorrect ->
                                if (wasCorrect) {
                                    viewModel.playSound("correct")
                                    correctCount++
                                } else {
                                    viewModel.playSound("wrong")
                                    if (!wrongAnswerIds.contains(liveVocab.id)) {
                                        wrongAnswerIds.add(liveVocab.id)
                                    }
                                    val mutable = sessionQueue.toMutableList()
                                    val insertIdx = minOf(currentIndex + 4, mutable.size)
                                    if (insertIdx > currentIndex) {
                                        mutable.add(insertIdx, item)
                                        sessionQueue = mutable
                                    }
                                }
                                viewModel.recordPracticeRating(liveVocab, if (wasCorrect) "easy" else "confused")
                            }

                            val onNextCard: () -> Unit = {
                                currentIndex++
                                if (currentIndex >= sessionQueue.size) {
                                    phase = "SUMMARY"
                                }
                            }

                            key("${currentIndex}_${item.vocabId}_${item.mode}_${item.wordType}") {
                                when (item.wordType) {
                                    "Noun" -> {
                                        val normalizedNoun = TopicPracticeEngine.normalizeNounForPractice(liveVocab)
                                        when (item.mode) {
                                            "ARTICLE" -> ArticlePracticeCard(
                                                noun = normalizedNoun,
                                                onCorrectAnswer = onAnswer,
                                                onNext = onNextCard,
                                                isDark = isDark,
                                                modifier = Modifier.weight(1f)
                                            )
                                            "MEANING" -> MeaningRecallCard(
                                                noun = normalizedNoun,
                                                onCorrectAnswer = onAnswer,
                                                onNext = onNextCard,
                                                isDark = isDark,
                                                onSpeak = { viewModel.speakGerman(it) },
                                                modifier = Modifier.weight(1f)
                                            )
                                            else -> TypedRecallCard(
                                                noun = normalizedNoun,
                                                onCorrectAnswer = onAnswer,
                                                onNext = onNextCard,
                                                isDark = isDark,
                                                onSpeak = { viewModel.speakGerman(it) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    "Verb" -> {
                                        when (item.mode) {
                                            "MEANING" -> VerbMeaningRecallCard(
                                                verb = liveVocab,
                                                frontAspect = item.frontAspect,
                                                backAspect = item.backAspect,
                                                onCorrectAnswer = onAnswer,
                                                onNext = onNextCard,
                                                isDark = isDark,
                                                onSpeak = { viewModel.speakGerman(it) },
                                                modifier = Modifier.weight(1f)
                                            )
                                            else -> VerbTypedRecallCard(
                                                verb = liveVocab,
                                                frontAspect = item.frontAspect,
                                                backAspect = item.backAspect,
                                                onCorrectAnswer = onAnswer,
                                                onNext = onNextCard,
                                                isDark = isDark,
                                                onSpeak = { viewModel.speakGerman(it) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    "Adjective" -> {
                                        when (item.mode) {
                                            "MEANING" -> AdjectiveMeaningRecallCard(
                                                adjective = liveVocab,
                                                frontAspect = item.frontAspect,
                                                backAspect = item.backAspect,
                                                onCorrectAnswer = onAnswer,
                                                onNext = onNextCard,
                                                isDark = isDark,
                                                onSpeak = { viewModel.speakGerman(it) },
                                                modifier = Modifier.weight(1f)
                                            )
                                            else -> AdjectiveTypedRecallCard(
                                                adjective = liveVocab,
                                                frontAspect = item.frontAspect,
                                                backAspect = item.backAspect,
                                                onCorrectAnswer = onAnswer,
                                                onNext = onNextCard,
                                                isDark = isDark,
                                                onSpeak = { viewModel.speakGerman(it) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    else -> {
                                        when (item.mode) {
                                            "MEANING" -> OthersMeaningRecallCard(
                                                word = liveVocab,
                                                onCorrectAnswer = onAnswer,
                                                onNext = onNextCard,
                                                isDark = isDark,
                                                onSpeak = { viewModel.speakGerman(it) },
                                                modifier = Modifier.weight(1f)
                                            )
                                            else -> OthersTypedRecallCard(
                                                word = liveVocab,
                                                onCorrectAnswer = onAnswer,
                                                onNext = onNextCard,
                                                isDark = isDark,
                                                onSpeak = { viewModel.speakGerman(it) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "SUMMARY" -> {
                    val themaTitle = selectedThemaEntry?.let {
                        "Thema ${formatSerialNumber(it.thema.themaNumber)}: ${it.thema.themaName}"
                    } ?: "Topic Practice"
                    val hasMistakes = wrongAnswerIds.isNotEmpty()
                    PracticeSummaryScreen(
                        totalQuestions = originalSessionCount,
                        correctCount = correctCount,
                        modeTitle = themaTitle,
                        onRestart = { startSession() },
                        onBackToSelection = { phase = "SETUP" },
                        onBackHome = { viewModel.setScreen("practice") },
                        isDark = isDark,
                        onReviewDifficult = if (hasMistakes) {
                            {
                                val wrongSet = wrongAnswerIds.toSet()
                                val reviewWords = themaWords.filter { it.id in wrongSet }
                                val reviewQueue = TopicPracticeEngine.buildTopicQuestionQueue(
                                    themaWords = reviewWords,
                                    nounModes = nounModes,
                                    verbConfig = verbConfig,
                                    adjectiveConfig = adjectiveConfig,
                                    otherSubtypeModes = otherSubtypeModes,
                                    isShuffle = isShuffle
                                )
                                startSession(reviewQueue)
                            }
                        } else null
                    )
                }
            }
        }
    }

    // Safe Thema Deletion Dialog
    if (themaToDelete != null) {
        val target = themaToDelete!!
        AlertDialog(
            onDismissRequest = { themaToDelete = null },
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = "Delete Thema Grouping?",
                    fontWeight = FontWeight.Black,
                    color = if (isDark) Color.White else DuoSlate
                )
            },
            text = {
                Text(
                    text = "Remove Thema ${formatSerialNumber(target.themaNumber)} (${target.themaName}) from Level ${target.cefrLevel}?\n\nYour vocabulary words, Learned Vocabulary serial numbering, and Existing Practice data will stay completely intact.",
                    fontSize = 13.sp,
                    color = if (isDark) DuoDarkText else DuoSlate
                )
            },
            dismissButton = {
                TextButton(onClick = { themaToDelete = null }) {
                    Text("Cancel", fontWeight = FontWeight.Bold)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteThemaSafely(target)
                        themaToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DuoRed),
                    modifier = Modifier.testTag("confirm_delete_thema_btn")
                ) {
                    Text("Delete Thema", fontWeight = FontWeight.Black, color = Color.White)
                }
            }
        )
    }
}

private fun toggleMode(current: Set<String>, mode: String): Set<String> {
    return if (mode in current) current - mode else current + mode
}

@Composable
private fun TopicCategoryOptionCard(
    title: String,
    accentColor: Color,
    isDark: Boolean,
    badgeText: String,
    testTag: String,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by remember { mutableStateOf(true) }
    Card(
        colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(1.dp, RoundedCornerShape(18.dp))
            .border(1.5.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(18.dp))
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(accentColor, CircleShape)
                    )
                    Text(
                        text = title,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        color = if (isDark) Color.White else DuoSlate
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = accentColor.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = DuoGray,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
            }
        }
    }
}

@Composable
private fun TopicModeToggleChip(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    accentColor: Color,
    isDark: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = when {
            !enabled -> if (isDark) DuoDarkSurface.copy(alpha = 0.4f) else DuoLightGray.copy(alpha = 0.5f)
            selected -> accentColor
            else -> if (isDark) DuoDarkSurface else Color.White
        },
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = 1.5.dp,
            color = when {
                !enabled -> Color.Transparent
                selected -> accentColor
                else -> if (isDark) DuoDarkBorder else DuoLightGray
            }
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Black,
            color = when {
                !enabled -> DuoGray.copy(alpha = 0.5f)
                selected -> Color.White
                else -> if (isDark) DuoDarkText else DuoSlate
            },
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}
