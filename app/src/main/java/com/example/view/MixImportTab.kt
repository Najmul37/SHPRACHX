package com.example.view

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.ThemaEntity
import com.example.data.database.VocabThemaLinkEntity
import com.example.data.database.VocabularyEntity
import com.example.data.database.formatSerialNumber
import com.example.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.mixImportSection(
    isDark: Boolean,
    selectedLevel: String,
    onLevelChange: (String) -> Unit,
    themaName: String,
    onThemaNameChange: (String) -> Unit,
    targetExistingThemaId: String?,
    onTargetExistingThemaChange: (String?) -> Unit,
    mixInputText: String,
    onMixInputChange: (String) -> Unit,
    validationResult: MixValidationResult?,
    smartAnalysis: SmartDuplicateAnalysis? = null,
    smartReviewItems: List<SmartDuplicateItem> = emptyList(),
    isApplyingSmartMix: Boolean = false,
    onToggleSmartCheckbox: (String) -> Unit = {},
    onChangeSmartAction: (String, SmartWordAction) -> Unit = { _, _ -> },
    onSelectAllInBucket: (SmartReviewBucket) -> Unit = {},
    onDeselectAllInBucket: (SmartReviewBucket) -> Unit = {},
    onConfirmSmartApply: () -> Unit = {},
    onValidate: () -> Unit,
    onSaveValid: (List<VocabularyEntity>) -> Unit,
    allThemas: List<ThemaEntity>,
    allVocab: List<VocabularyEntity>,
    allVocabThemaLinks: List<VocabThemaLinkEntity> = emptyList(),
    mixErrorMessage: String?,
    mixSuccessMessage: String?
) {
    val activeLevelThemas = allThemas.filter {
        !it.isDeleted && it.cefrLevel.equals(selectedLevel, ignoreCase = true)
    }.sortedBy { it.themaNumber }

    val nextThemaNumber = ThemaCreatorEngine.computeNextThemaNumber(allThemas, selectedLevel)
    val selectedExistingThema = activeLevelThemas.firstOrNull { it.themaId == targetExistingThemaId }

    item(key = "mix_input_card") {
        Card(
            colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🧩 MIX IMPORT (THEMA BATCH)",
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        color = DuoGreen
                    )
                    Surface(
                        color = DuoBlue.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        val badgeLabel = if (selectedExistingThema != null) {
                            "$selectedLevel • Thema ${formatSerialNumber(selectedExistingThema.themaNumber)}"
                        } else {
                            "$selectedLevel • Thema ${formatSerialNumber(nextThemaNumber)}"
                        }
                        Text(
                            text = badgeLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            color = DuoBlueDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Step 1: Select CEFR Level
                Text(
                    text = "1. SELECT CEFR LEVEL:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = DuoGray
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MixImportParser.SUPPORTED_LEVELS.forEach { lvl ->
                        val isSelected = selectedLevel.equals(lvl, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) DuoGreen else (if (isDark) DuoDarkSurface else DuoSoftGray)
                                )
                                .border(
                                    width = 1.5.dp,
                                    color = if (isSelected) DuoGreenDark else (if (isDark) DuoDarkBorder else DuoLightGray),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onLevelChange(lvl) }
                                .padding(vertical = 8.dp)
                                .testTag("mix_level_chip_$lvl"),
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

                // Step 2: Enter Thema Name
                Text(
                    text = "2. ENTER THEMA NAME (Per-Level Auto Numbered):",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = DuoGray
                )
                OutlinedTextField(
                    value = themaName,
                    onValueChange = { onThemaNameChange(it) },
                    singleLine = true,
                    placeholder = { Text("e.g. Alltag & Einkaufen", fontSize = 13.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                        unfocusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                        focusedContainerColor = if (isDark) DuoDarkSurface else Color.White,
                        unfocusedContainerColor = if (isDark) DuoDarkSurface else Color.White,
                        focusedBorderColor = DuoGreen,
                        unfocusedBorderColor = if (isDark) DuoDarkBorder else DuoLightGray
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mix_thema_name_input")
                )

                // Optional selector to append into an existing Thema in the same Level or create new
                if (activeLevelThemas.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val createNewSelected = targetExistingThemaId == null
                        FilterChip(
                            selected = createNewSelected,
                            onClick = { onTargetExistingThemaChange(null) },
                            label = {
                                Text(
                                    "New Thema ${formatSerialNumber(nextThemaNumber)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            modifier = Modifier.testTag("mix_thema_mode_new")
                        )
                        activeLevelThemas.forEach { existing ->
                            val wordCount = TopicPracticeEngine.filterTopicWords(
                                allVocab = allVocab,
                                level = selectedLevel,
                                themaId = existing.themaId,
                                allLinks = allVocabThemaLinks
                            ).size
                            if (wordCount > 0) {
                                FilterChip(
                                    selected = targetExistingThemaId == existing.themaId,
                                    onClick = {
                                        onTargetExistingThemaChange(existing.themaId)
                                        onThemaNameChange(existing.themaName)
                                    },
                                    label = {
                                        Text(
                                            "Add to Thema ${formatSerialNumber(existing.themaNumber)}: ${existing.themaName}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    modifier = Modifier.testTag("mix_thema_existing_${existing.themaNumber}")
                                )
                            }
                        }
                    }
                }

                // Step 3: Paste Mixed Vocabulary Block
                Text(
                    text = "3. PASTE MIXED VOCABULARY BLOCK (Nouns, Verbs, Adj, Adv, Prep, Conj...):",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = DuoGray
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onMixInputChange(MixImportParser.getSampleMixTemplate())
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDark) DuoDarkSurface else Color.White,
                            contentColor = if (isDark) Color.White else DuoSlate
                        ),
                        border = BorderStroke(1.dp, if (isDark) DuoDarkBorder else DuoLightGray),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("mix_load_sample_btn"),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text("💡 Load Sample Mix", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { onMixInputChange("") },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDark) DuoDarkSurface else Color.White,
                            contentColor = if (isDark) Color.White else DuoSlate
                        ),
                        border = BorderStroke(1.dp, if (isDark) DuoDarkBorder else DuoLightGray),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(0.7f)
                            .height(38.dp)
                            .testTag("mix_clear_btn"),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text("🗑️ Clear", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedTextField(
                    value = mixInputText,
                    onValueChange = onMixInputChange,
                    placeholder = {
                        Text(
                            "Paste mixed vocabulary records here...\nSupported keys: WORD:, PLURAL:, PATTERN:, PRÄT:, PERFEKT:, GRAMMAR:, COMPARATIVE:, SUPERLATIVE:, EN:, BN:, TYPE:, EXAMPLE:, LEVEL:",
                            fontSize = 11.sp
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .testTag("mix_textarea_input"),
                    shape = RoundedCornerShape(12.dp),
                    textStyle = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                        unfocusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                        focusedContainerColor = if (isDark) DuoDarkSurface else Color.White,
                        unfocusedContainerColor = if (isDark) DuoDarkSurface else Color.White,
                        focusedBorderColor = DuoBlue,
                        unfocusedBorderColor = if (isDark) DuoDarkBorder else DuoLightGray
                    )
                )

                // Step 4: Validate Mix Block Button
                DuoButton(
                    onClick = onValidate,
                    backgroundColor = DuoBlue,
                    shadowColor = DuoBlueDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mix_validate_btn")
                ) {
                    Icon(Icons.Default.FactCheck, contentDescription = "Validate mix block", tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("VALIDATE MIX BLOCK & PREVIEW", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
            }
        }
    }

    if (!mixErrorMessage.isNullOrBlank()) {
        item(key = "mix_error_banner") {
            Card(
                colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoRedLight),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, DuoRed, RoundedCornerShape(12.dp))
                    .testTag("mix_error_banner")
            ) {
                Text(
                    text = mixErrorMessage,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) DuoDarkText else DuoRedDark,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    }

    if (!mixSuccessMessage.isNullOrBlank()) {
        item(key = "mix_success_banner") {
            Card(
                colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoGreenLight.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, DuoGreen, RoundedCornerShape(12.dp))
                    .testTag("mix_success_banner")
            ) {
                Text(
                    text = mixSuccessMessage,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) DuoDarkText else DuoGreenDark,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    }

    // Step 5: Validation Preview Summary & Smart Duplicate Review
    if (validationResult != null) {
        item(key = "mix_preview_summary") {
            Card(
                colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkSurface else DuoSoftGray),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(16.dp))
                    .testTag("mix_preview_summary_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "📊 MIX IMPORT PREVIEW",
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        color = DuoBlue
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val assignedNum = selectedExistingThema?.themaNumber ?: nextThemaNumber
                            Text(
                                text = "Thema ${formatSerialNumber(assignedNum)}: ${validationResult.effectiveThemaName}",
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp,
                                color = if (isDark) Color.White else DuoSlate
                            )
                            if (validationResult.detectedThema.isNotBlank() &&
                                !validationResult.detectedThema.equals(validationResult.effectiveThemaName, ignoreCase = true)
                            ) {
                                Text(
                                    text = "Detected header in paste: ${validationResult.detectedThema}",
                                    fontSize = 11.sp,
                                    color = DuoGray
                                )
                            }
                        }
                        Surface(
                            color = DuoGreen.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Level ${validationResult.selectedLevel}",
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                color = DuoGreenDark,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = "Total Records Parsed: ${validationResult.totalRecords}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) DuoDarkText else DuoSlate
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "✓ New: ${validationResult.validRecords.size}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = DuoGreenDark
                        )
                        if (validationResult.duplicates.isNotEmpty()) {
                            Text(
                                text = "⚠ Existing/Duplicates: ${validationResult.duplicates.size}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = DuoOrange
                            )
                        }
                        if (validationResult.invalidRecords.isNotEmpty()) {
                            Text(
                                text = "✕ Invalid: ${validationResult.invalidRecords.size}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = DuoRed
                            )
                        }
                    }

                    if (validationResult.typeCounts.isNotEmpty()) {
                        HorizontalDivider(color = if (isDark) DuoDarkBorder else DuoLightGray)
                        Text(
                            text = "DETECTED WORD TYPES",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            color = DuoGray
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            validationResult.typeCounts.forEach { (typeName, count) ->
                                Surface(
                                    color = if (isDark) DuoDarkCard else Color.White,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (isDark) DuoDarkBorder else DuoLightGray)
                                ) {
                                    Text(
                                        text = "$typeName: $count",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDark) DuoDarkText else DuoSlate,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Invalid Records Breakdown
        if (validationResult.invalidRecords.isNotEmpty()) {
            item(key = "mix_invalid_records") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else Color(0xFFFFECEF)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, DuoRed, RoundedCornerShape(14.dp))
                        .testTag("mix_invalid_records_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = "Invalid entries", tint = DuoRed, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "INVALID RECORDS (${validationResult.invalidRecords.size})",
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                color = DuoRed
                            )
                        }
                        validationResult.invalidRecords.take(8).forEach { invalid ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (isDark) DuoDarkSurface else Color.White.copy(alpha = 0.7f),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = "#${invalid.recordIndex} (${invalid.wordPreview}): ${invalid.reason}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DuoRed
                                )
                                Text(
                                    text = invalid.rawSnippet,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = DuoGray,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (validationResult.invalidRecords.size > 8) {
                            Text(
                                text = "...and ${validationResult.invalidRecords.size - 8} more invalid records.",
                                fontSize = 10.sp,
                                color = DuoGray
                            )
                        }
                    }
                }
            }
        }

        val showSmartReviewFlow = smartAnalysis != null &&
            smartReviewItems.isNotEmpty() &&
            smartAnalysis.hasExistingOrReviewMatches

        if (showSmartReviewFlow && smartAnalysis != null) {
            // Intra-batch duplicates warning if present
            if (smartAnalysis.intraBatchDuplicates.isNotEmpty()) {
                item(key = "mix_intra_batch_duplicates") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else Color(0xFFFFF7ED)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, DuoOrange, RoundedCornerShape(14.dp))
                            .testTag("mix_intra_duplicates_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "REPEATED IN THIS PASTE (${smartAnalysis.intraBatchDuplicates.size})",
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                color = DuoOrange
                            )
                            smartAnalysis.intraBatchDuplicates.take(8).forEach { dup ->
                                Text(
                                    text = "• #${dup.recordIndex} '${dup.entity.word}': ${dup.reason}",
                                    fontSize = 11.sp,
                                    color = if (isDark) DuoDarkText else DuoSlate
                                )
                            }
                        }
                    }
                }
            }

            val newItems = smartReviewItems.filter { it.bucket == SmartReviewBucket.NEW_WORD }
            val groupAItems = smartReviewItems.filter { it.bucket == SmartReviewBucket.GROUP_A_UNASSIGNED }
            val groupBItems = smartReviewItems.filter { it.bucket == SmartReviewBucket.GROUP_B_ASSIGNED }
            val possibleItems = smartReviewItems.filter { it.bucket == SmartReviewBucket.POSSIBLE_MATCH }

            // 1. NEW WORDS SECTION
            if (newItems.isNotEmpty()) {
                item(key = "smart_new_header") {
                    SmartBucketHeaderCard(
                        title = "NEW VOCABULARY (${newItems.size})",
                        subtitle = "Not found in database — will be created & assigned to target Thema",
                        accentColor = DuoGreen,
                        isDark = isDark,
                        selectAllTag = "smart_new_select_all",
                        deselectAllTag = "smart_new_deselect_all",
                        onSelectAll = { onSelectAllInBucket(SmartReviewBucket.NEW_WORD) },
                        onDeselectAll = { onDeselectAllInBucket(SmartReviewBucket.NEW_WORD) }
                    )
                }
                items(
                    items = newItems,
                    key = { "smart_item_${it.uid}" }
                ) { item ->
                    SmartDuplicateReviewRowCard(
                        item = item,
                        isDark = isDark,
                        onToggleCheckbox = { onToggleSmartCheckbox(item.uid) },
                        onSelectAction = { action -> onChangeSmartAction(item.uid, action) }
                    )
                }
            }

            // 2. GROUP A — EXISTING WORDS NOT ASSIGNED TO ANY THEMA
            if (groupAItems.isNotEmpty()) {
                item(key = "smart_group_a_header") {
                    SmartBucketHeaderCard(
                        title = "NOT ASSIGNED TO ANY THEMA (${groupAItems.size})",
                        subtitle = "Group A: Already in vocabulary without any Thema — link safely without creating duplicates",
                        accentColor = DuoBlue,
                        isDark = isDark,
                        selectAllTag = "smart_group_a_select_all",
                        deselectAllTag = "smart_group_a_deselect_all",
                        onSelectAll = { onSelectAllInBucket(SmartReviewBucket.GROUP_A_UNASSIGNED) },
                        onDeselectAll = { onDeselectAllInBucket(SmartReviewBucket.GROUP_A_UNASSIGNED) }
                    )
                }
                items(
                    items = groupAItems,
                    key = { "smart_item_${it.uid}" }
                ) { item ->
                    SmartDuplicateReviewRowCard(
                        item = item,
                        isDark = isDark,
                        onToggleCheckbox = { onToggleSmartCheckbox(item.uid) },
                        onSelectAction = { action -> onChangeSmartAction(item.uid, action) }
                    )
                }
            }

            // 3. GROUP B — EXISTING WORDS ALREADY ASSIGNED TO A THEMA
            if (groupBItems.isNotEmpty()) {
                item(key = "smart_group_b_header") {
                    SmartBucketHeaderCard(
                        title = "ALREADY ASSIGNED TO A THEMA (${groupBItems.size})",
                        subtitle = "Group B: Choose Keep, Move, Keep in Both Themen, or Delete per word",
                        accentColor = DuoOrange,
                        isDark = isDark,
                        selectAllTag = "smart_group_b_select_all",
                        deselectAllTag = "smart_group_b_deselect_all",
                        onSelectAll = { onSelectAllInBucket(SmartReviewBucket.GROUP_B_ASSIGNED) },
                        onDeselectAll = { onDeselectAllInBucket(SmartReviewBucket.GROUP_B_ASSIGNED) }
                    )
                }
                items(
                    items = groupBItems,
                    key = { "smart_item_${it.uid}" }
                ) { item ->
                    SmartDuplicateReviewRowCard(
                        item = item,
                        isDark = isDark,
                        onToggleCheckbox = { onToggleSmartCheckbox(item.uid) },
                        onSelectAction = { action -> onChangeSmartAction(item.uid, action) }
                    )
                }
            }

            // 4. POSSIBLE MATCHES REQUIRING REVIEW
            if (possibleItems.isNotEmpty()) {
                item(key = "smart_possible_header") {
                    SmartBucketHeaderCard(
                        title = "POSSIBLE MATCHES REQUIRING REVIEW (${possibleItems.size})",
                        subtitle = "Similar article, reflexive, or POS difference — choose whether to link, create separate, or delete",
                        accentColor = DuoYellowDark,
                        isDark = isDark,
                        selectAllTag = "smart_possible_select_all",
                        deselectAllTag = "smart_possible_deselect_all",
                        onSelectAll = { onSelectAllInBucket(SmartReviewBucket.POSSIBLE_MATCH) },
                        onDeselectAll = { onDeselectAllInBucket(SmartReviewBucket.POSSIBLE_MATCH) }
                    )
                }
                items(
                    items = possibleItems,
                    key = { "smart_item_${it.uid}" }
                ) { item ->
                    SmartDuplicateReviewRowCard(
                        item = item,
                        isDark = isDark,
                        onToggleCheckbox = { onToggleSmartCheckbox(item.uid) },
                        onSelectAction = { action -> onChangeSmartAction(item.uid, action) }
                    )
                }
            }

            // 5. LIVE ACTION SUMMARY & CONFIRMATION BUTTON
            item(key = "smart_action_summary_and_confirm") {
                val summary = SmartDuplicateEngine.buildSummary(
                    items = smartReviewItems,
                    targetThemaName = themaName.ifBlank { validationResult.effectiveThemaName },
                    targetExistingThemaId = targetExistingThemaId
                )
                SmartActionSummaryCard(
                    summary = summary,
                    isDark = isDark,
                    isApplying = isApplyingSmartMix,
                    onConfirmApply = onConfirmSmartApply
                )
            }
        } else {
            // Standard Mix Import view preserved cleanly when all records are genuinely new
            if (validationResult.duplicates.isNotEmpty()) {
                item(key = "mix_duplicate_records") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else Color(0xFFFFF7ED)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, DuoOrange, RoundedCornerShape(14.dp))
                            .testTag("mix_duplicates_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Info, contentDescription = "Duplicate entries", tint = DuoOrange, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "DUPLICATE RECORDS (${validationResult.duplicates.size})",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    color = DuoOrange
                                )
                            }
                            validationResult.duplicates.take(8).forEach { dup ->
                                Text(
                                    text = "• #${dup.recordIndex} '${dup.entity.word}': ${dup.reason}",
                                    fontSize = 11.sp,
                                    color = if (isDark) DuoDarkText else DuoSlate
                                )
                            }
                            if (validationResult.duplicates.size > 8) {
                                Text(
                                    text = "...and ${validationResult.duplicates.size - 8} more duplicates.",
                                    fontSize = 10.sp,
                                    color = DuoGray
                                )
                            }
                        }
                    }
                }
            }

            // Valid Records Preview List
            if (validationResult.validRecords.isNotEmpty()) {
                item(key = "mix_valid_header") {
                    Text(
                        text = "VALIDATED RECORDS (${validationResult.validRecords.size}):",
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        color = DuoGreenDark
                    )
                }

                itemsIndexed(
                    items = validationResult.validRecords,
                    key = { index, item -> "mix_valid_${index}_${item.word}" }
                ) { index, item ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(12.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${formatSerialNumber(index + 1)} • ${item.word}",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp,
                                    color = if (isDark) Color.White else DuoSlate,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = DuoBlue.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = item.partOfSpeech,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        color = DuoBlueDark,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            val meaningLine = listOf(item.englishMeaning, item.banglaMeaning)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                            Text(
                                text = meaningLine,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDark) DuoDarkText else DuoSlate
                            )

                            val grammarLine = when (item.partOfSpeech) {
                                "Noun" -> listOfNotNull(
                                    item.pluralForm.takeIf { it.isNotBlank() }?.let { "Plural: $it" },
                                    item.pluralPattern.takeIf { it.isNotBlank() }?.let { "Pattern: $it" }
                                ).joinToString(" | ")
                                "Verb" -> listOfNotNull(
                                    item.praeteritumForm.takeIf { it.isNotBlank() }?.let { "Prät: $it" },
                                    item.perfektForm.takeIf { it.isNotBlank() }?.let { "Perfekt: $it" },
                                    item.grammarForm.takeIf { it.isNotBlank() }?.let { "Grammar: $it" }
                                ).joinToString(" | ")
                                "Adjective" -> listOfNotNull(
                                    item.comparativeForm.takeIf { it.isNotBlank() }?.let { "Comp: $it" },
                                    item.superlativeForm.takeIf { it.isNotBlank() }?.let { "Sup: $it" }
                                ).joinToString(" | ")
                                else -> ""
                            }
                            if (grammarLine.isNotBlank()) {
                                Text(
                                    text = grammarLine,
                                    fontSize = 11.sp,
                                    color = DuoGreenDark,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Step 6: Save Controls with Validation Safeguards
            item(key = "mix_save_controls") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (validationResult.validRecords.isEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkSurface else DuoSoftGray),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No valid records available to save. Review the errors above and re-validate.",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = DuoGray,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else if (validationResult.hasIssues) {
                        Text(
                            text = "⚠️ Some records were flagged as invalid or duplicate. You can fix the block and re-validate, or explicitly save only the ${validationResult.validRecords.size} valid words.",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DuoOrange
                        )
                        DuoButton(
                            onClick = { onSaveValid(validationResult.validRecords) },
                            backgroundColor = DuoOrange,
                            shadowColor = DuoOrangeDark,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mix_save_valid_only_btn")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = "Save valid words only", tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "SAVE VALID ONLY (${validationResult.validRecords.size} WORDS)",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        DuoButton(
                            onClick = { onSaveValid(validationResult.validRecords) },
                            backgroundColor = DuoGreen,
                            shadowColor = DuoGreenDark,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mix_save_btn")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = "Save mix batch", tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "SAVE ${validationResult.validRecords.size} WORDS TO THEMA",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartBucketHeaderCard(
    title: String,
    subtitle: String,
    accentColor: Color,
    isDark: Boolean,
    selectAllTag: String,
    deselectAllTag: String,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) DuoDarkSurface else accentColor.copy(alpha = 0.08f)
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                fontWeight = FontWeight.Black,
                fontSize = 12.sp,
                color = accentColor
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = if (isDark) DuoDarkText.copy(alpha = 0.85f) else DuoSlate
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onSelectAll,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .testTag(selectAllTag)
                ) {
                    Text("Select All", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onDeselectAll,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .testTag(deselectAllTag)
                ) {
                    Text("Deselect All", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartDuplicateReviewRowCard(
    item: SmartDuplicateItem,
    isDark: Boolean,
    onToggleCheckbox: () -> Unit,
    onSelectAction: (SmartWordAction) -> Unit
) {
    val existing = item.matchedExisting
    val borderColor = when (item.action) {
        SmartWordAction.DELETE_EXISTING -> DuoRed
        SmartWordAction.MOVE_TO_NEW_THEMA -> DuoOrange
        SmartWordAction.KEEP_IN_BOTH_THEMEN -> DuoBlue
        SmartWordAction.ADD_TO_NEW_THEMA, SmartWordAction.CREATE_AS_NEW_WORD -> DuoGreen
        SmartWordAction.KEEP_UNCHANGED -> if (isDark) DuoDarkBorder else DuoLightGray
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, borderColor, RoundedCornerShape(14.dp))
            .testTag("smart_row_${item.uid}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = item.isSelected,
                    onCheckedChange = { onToggleCheckbox() },
                    modifier = Modifier.testTag("smart_checkbox_${item.uid}")
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = existing?.word ?: item.parsedEntity.word,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        color = if (isDark) Color.White else DuoSlate
                    )
                    val meaning = listOf(
                        existing?.englishMeaning?.ifBlank { item.parsedEntity.englishMeaning } ?: item.parsedEntity.englishMeaning,
                        existing?.banglaMeaning?.ifBlank { item.parsedEntity.banglaMeaning } ?: item.parsedEntity.banglaMeaning
                    ).filter { it.isNotBlank() }.joinToString(" • ")
                    if (meaning.isNotBlank()) {
                        Text(
                            text = meaning,
                            fontSize = 11.sp,
                            color = DuoGray,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        color = DuoBlue.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${existing?.cefrLevel ?: item.parsedEntity.cefrLevel} • ${existing?.partOfSpeech ?: item.parsedEntity.partOfSpeech}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            color = DuoBlueDark,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    when (item.bucket) {
                        SmartReviewBucket.NEW_WORD -> {
                            Surface(color = DuoGreen.copy(alpha = 0.14f), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "New",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = DuoGreenDark,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        SmartReviewBucket.GROUP_A_UNASSIGNED -> {
                            Surface(color = DuoBlue.copy(alpha = 0.12f), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "Not Assigned",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = DuoBlueDark,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        SmartReviewBucket.GROUP_B_ASSIGNED -> {
                            Surface(color = DuoOrange.copy(alpha = 0.14f), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "${item.currentThemas.size} Thema(s)",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = DuoOrangeDark,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        SmartReviewBucket.POSSIBLE_MATCH -> {
                            Surface(color = DuoYellow.copy(alpha = 0.25f), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "Needs Review",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = DuoYellowDark,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (item.bucket == SmartReviewBucket.POSSIBLE_MATCH) {
                Text(
                    text = "⚠️ ${item.matchReason}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = DuoYellowDark
                )
            }

            if (item.currentThemas.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item.currentThemas.forEach { membership ->
                        Surface(
                            color = if (isDark) DuoDarkSurface else Color.White,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, DuoOrange.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "Current: ${membership.displayLabel}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) DuoDarkText else DuoSlate,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Per-word independent action chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                when (item.bucket) {
                    SmartReviewBucket.NEW_WORD -> {
                        SmartActionChip(
                            label = "Add to Thema",
                            selected = item.action == SmartWordAction.ADD_TO_NEW_THEMA,
                            accentColor = DuoGreen,
                            testTag = "smart_action_${item.uid}_add",
                            onClick = { onSelectAction(SmartWordAction.ADD_TO_NEW_THEMA) }
                        )
                        SmartActionChip(
                            label = "Skip",
                            selected = item.action == SmartWordAction.KEEP_UNCHANGED,
                            accentColor = DuoGray,
                            testTag = "smart_action_${item.uid}_keep",
                            onClick = { onSelectAction(SmartWordAction.KEEP_UNCHANGED) }
                        )
                    }
                    SmartReviewBucket.GROUP_A_UNASSIGNED -> {
                        SmartActionChip(
                            label = "Keep",
                            selected = item.action == SmartWordAction.KEEP_UNCHANGED,
                            accentColor = DuoGray,
                            testTag = "smart_action_${item.uid}_keep",
                            onClick = { onSelectAction(SmartWordAction.KEEP_UNCHANGED) }
                        )
                        SmartActionChip(
                            label = "Add to Thema",
                            selected = item.action == SmartWordAction.ADD_TO_NEW_THEMA,
                            accentColor = DuoGreen,
                            testTag = "smart_action_${item.uid}_add",
                            onClick = { onSelectAction(SmartWordAction.ADD_TO_NEW_THEMA) }
                        )
                        SmartActionChip(
                            label = "Delete",
                            selected = item.action == SmartWordAction.DELETE_EXISTING,
                            accentColor = DuoRed,
                            testTag = "smart_action_${item.uid}_delete",
                            onClick = { onSelectAction(SmartWordAction.DELETE_EXISTING) }
                        )
                    }
                    SmartReviewBucket.GROUP_B_ASSIGNED -> {
                        SmartActionChip(
                            label = "Keep",
                            selected = item.action == SmartWordAction.KEEP_UNCHANGED,
                            accentColor = DuoGray,
                            testTag = "smart_action_${item.uid}_keep",
                            onClick = { onSelectAction(SmartWordAction.KEEP_UNCHANGED) }
                        )
                        SmartActionChip(
                            label = "Move",
                            selected = item.action == SmartWordAction.MOVE_TO_NEW_THEMA,
                            accentColor = DuoOrange,
                            testTag = "smart_action_${item.uid}_move",
                            onClick = { onSelectAction(SmartWordAction.MOVE_TO_NEW_THEMA) }
                        )
                        SmartActionChip(
                            label = "Both Themen",
                            selected = item.action == SmartWordAction.KEEP_IN_BOTH_THEMEN,
                            accentColor = DuoBlue,
                            testTag = "smart_action_${item.uid}_both",
                            onClick = { onSelectAction(SmartWordAction.KEEP_IN_BOTH_THEMEN) }
                        )
                        SmartActionChip(
                            label = "Delete",
                            selected = item.action == SmartWordAction.DELETE_EXISTING,
                            accentColor = DuoRed,
                            testTag = "smart_action_${item.uid}_delete",
                            onClick = { onSelectAction(SmartWordAction.DELETE_EXISTING) }
                        )
                    }
                    SmartReviewBucket.POSSIBLE_MATCH -> {
                        SmartActionChip(
                            label = "Keep",
                            selected = item.action == SmartWordAction.KEEP_UNCHANGED,
                            accentColor = DuoGray,
                            testTag = "smart_action_${item.uid}_keep",
                            onClick = { onSelectAction(SmartWordAction.KEEP_UNCHANGED) }
                        )
                        SmartActionChip(
                            label = "Link Existing",
                            selected = item.action == SmartWordAction.ADD_TO_NEW_THEMA,
                            accentColor = DuoGreen,
                            testTag = "smart_action_${item.uid}_add",
                            onClick = { onSelectAction(SmartWordAction.ADD_TO_NEW_THEMA) }
                        )
                        SmartActionChip(
                            label = "Create New",
                            selected = item.action == SmartWordAction.CREATE_AS_NEW_WORD,
                            accentColor = DuoBlue,
                            testTag = "smart_action_${item.uid}_create_new",
                            onClick = { onSelectAction(SmartWordAction.CREATE_AS_NEW_WORD) }
                        )
                        SmartActionChip(
                            label = "Delete",
                            selected = item.action == SmartWordAction.DELETE_EXISTING,
                            accentColor = DuoRed,
                            testTag = "smart_action_${item.uid}_delete",
                            onClick = { onSelectAction(SmartWordAction.DELETE_EXISTING) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartActionChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = accentColor.copy(alpha = 0.2f),
            selectedLabelColor = accentColor
        ),
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
private fun SmartActionSummaryCard(
    summary: SmartActionSummary,
    isDark: Boolean,
    isApplying: Boolean,
    onConfirmApply: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkSurface else DuoSoftGray),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, DuoBlue, RoundedCornerShape(16.dp))
            .testTag("smart_action_summary_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "📋 IMPORT & ACTION SUMMARY",
                fontWeight = FontWeight.Black,
                fontSize = 12.sp,
                color = DuoBlue
            )
            Text(
                text = "Total imported: ${summary.totalImportedRecords} • New: ${summary.newRecordsCount} • Group A (Unassigned): ${summary.groupAUnassignedCount} • Group B (Assigned): ${summary.groupBAssignedCount} • Review: ${summary.possibleMatchCount}",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isDark) DuoDarkText else DuoSlate
            )
            HorizontalDivider(color = if (isDark) DuoDarkBorder else DuoLightGray)
            Text(
                text = "Queued Actions -> Add: ${summary.addToNewThemaCount + summary.createAsNewCount} • Move: ${summary.moveToNewThemaCount} • Both Themen: ${summary.keepInBothCount} • Keep Unchanged: ${summary.keepExistingCount + summary.noActionCount} • Delete: ${summary.deleteCount}",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color.White else DuoSlate
            )

            if (summary.conflictError != null) {
                Text(
                    text = "⚠️ ${summary.conflictError}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = DuoRed,
                    modifier = Modifier.testTag("smart_summary_conflict_text")
                )
            }

            DuoButton(
                onClick = onConfirmApply,
                enabled = !isApplying && summary.conflictError == null,
                backgroundColor = if (summary.deleteCount > 0) DuoOrange else DuoGreen,
                shadowColor = if (summary.deleteCount > 0) DuoOrangeDark else DuoGreenDark,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mix_confirm_apply_btn")
            ) {
                if (isApplying) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("APPLYING CHANGES...", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                } else {
                    Icon(Icons.Default.DoneAll, contentDescription = "Confirm and apply changes", tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "CONFIRM & APPLY CHANGES",
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
