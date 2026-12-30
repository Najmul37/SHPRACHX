package com.example.view

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.ThemaEntity
import com.example.data.database.VocabThemaLinkEntity
import com.example.data.database.VocabularyEntity
import com.example.data.database.formatSerialNumber
import com.example.ui.theme.*
import com.example.viewmodel.CreateThemaResult

@Composable
fun CreateThemaFromVocabPane(
    selectedLevel: String,
    allVocab: List<VocabularyEntity>,
    allThemas: List<ThemaEntity>,
    allLinks: List<VocabThemaLinkEntity>,
    isDark: Boolean,
    onCreateThema: (level: String, themaName: String, selectedIds: Set<Int>, onResult: (CreateThemaResult) -> Unit) -> Unit,
    onThemaCreated: (CreateThemaResult) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var themaName by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(setOf<Int>()) }
    var isSubmitting by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }
    var reconciliationNotice by remember { mutableStateOf<String?>(null) }
    var showNameTouched by remember { mutableStateOf(false) }

    val cleanLevel = remember(selectedLevel) { selectedLevel.trim().uppercase() }

    val previewNextThemaNumber = remember(allThemas, cleanLevel) {
        val maxNum = allThemas
            .filter { it.cefrLevel.equals(cleanLevel, ignoreCase = true) }
            .maxOfOrNull { it.themaNumber } ?: 0
        maxNum + 1
    }

    val partition = remember(allVocab, allThemas, allLinks, cleanLevel) {
        ThemaCreatorEngine.partitionLevelVocabulary(
            allVocab = allVocab,
            allThemas = allThemas,
            allLinks = allLinks,
            selectedLevel = cleanLevel
        )
    }

    val availableIdSet = remember(partition.availableWords) {
        partition.availableWords.mapTo(HashSet()) { it.id }
    }

    // Reconcile previously selected IDs if live DB state makes any selected word ineligible
    LaunchedEffect(availableIdSet) {
        val invalid = selectedIds.filter { it !in availableIdSet }.toSet()
        if (invalid.isNotEmpty()) {
            selectedIds = selectedIds - invalid
            reconciliationNotice = "${invalid.size} selected word(s) became unavailable and were deselected."
        }
    }

    val filtered = remember(partition, searchQuery) {
        ThemaCreatorEngine.filterPartitionBySearch(partition, searchQuery)
    }

    val nameValidationError = remember(allThemas, cleanLevel, themaName) {
        ThemaCreatorEngine.validateThemaNameForCreation(
            allThemas = allThemas,
            level = cleanLevel,
            themaName = themaName
        )
    }

    val showNameError = (showNameTouched || themaName.isNotEmpty()) && nameValidationError != null
    val canSubmit = !isSubmitting && nameValidationError == null && selectedIds.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Level & Thema Metadata Card
        Card(
            colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = DuoBlue.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("create_thema_level_badge")
                    ) {
                        Text(
                            text = "Selected Level: $cleanLevel",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = DuoBlue,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = DuoGreen.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Thema ${formatSerialNumber(previewNextThemaNumber)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = DuoGreenDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = themaName,
                    onValueChange = {
                        themaName = it
                        showNameTouched = true
                        submitError = null
                    },
                    label = { Text("Thema Name") },
                    placeholder = { Text("Enter Thema name...") },
                    singleLine = true,
                    isError = showNameError,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_thema_name_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                if (showNameError && nameValidationError != null) {
                    Text(
                        text = nameValidationError,
                        color = DuoRed,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("create_thema_name_error")
                    )
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search Vocabulary") },
                    placeholder = { Text("Search German, English, or Bangla...") },
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search vocabulary",
                            tint = DuoGray
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.testTag("create_thema_search_clear_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear search",
                                    tint = DuoGray
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_thema_search_input"),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        if (reconciliationNotice != null) {
            Surface(
                color = DuoOrange.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, DuoOrange.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_thema_reconciliation_notice")
            ) {
                Text(
                    text = reconciliationNotice ?: "",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DuoOrange,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        if (submitError != null) {
            Surface(
                color = DuoRed.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, DuoRed.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_thema_error_banner")
            ) {
                Text(
                    text = submitError ?: "",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = DuoRed,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }

        // Scrollable Two-Group Vocabulary List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("create_thema_vocab_list"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 8.dp)
        ) {
            // Section 1: Available Unassigned Vocabulary
            item(key = "header_available") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 2.dp)
                        .testTag("create_thema_available_header"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AVAILABLE TO SELECT (${filtered.availableWords.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = DuoGreenDark
                    )
                    if (partition.availableWords.isNotEmpty() && selectedIds.isNotEmpty()) {
                        Text(
                            text = "${selectedIds.size} selected",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = DuoBlue
                        )
                    }
                }
            }

            if (filtered.availableWords.isEmpty()) {
                item(key = "empty_available") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(12.dp))
                            .testTag("create_thema_empty_available")
                    ) {
                        val emptyMsg = if (partition.availableWords.isEmpty()) {
                            "No unassigned vocabulary words found in Level $cleanLevel."
                        } else {
                            "No available words match \"$searchQuery\"."
                        }
                        Text(
                            text = emptyMsg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DuoGray,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(
                    items = filtered.availableWords,
                    key = { "avail_${it.id}" }
                ) { vocab ->
                    val isSelected = vocab.id in selectedIds
                    AvailableVocabSelectionRow(
                        vocab = vocab,
                        isSelected = isSelected,
                        isDark = isDark,
                        onToggle = {
                            submitError = null
                            reconciliationNotice = null
                            selectedIds = if (isSelected) {
                                selectedIds - vocab.id
                            } else {
                                selectedIds + vocab.id
                            }
                        }
                    )
                }
            }

            // Section 2: Already Assigned to a Thema (Strictly Blocked)
            if (filtered.assignedWords.isNotEmpty() || (searchQuery.isBlank() && partition.assignedWords.isNotEmpty())) {
                item(key = "header_assigned") {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "ALREADY ASSIGNED TO A THEMA (${filtered.assignedWords.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = DuoGray,
                        modifier = Modifier
                            .padding(horizontal = 2.dp, vertical = 2.dp)
                            .testTag("create_thema_assigned_section_header")
                    )
                }

                items(
                    items = filtered.assignedWords,
                    key = { "assigned_${it.vocab.id}" }
                ) { item ->
                    BlockedAssignedVocabRow(
                        item = item,
                        isDark = isDark
                    )
                }
            }
        }

        // Sticky Bottom Summary & Create Action Bar
        Card(
            colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else Color.White),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selectedIds.size} ${if (selectedIds.size == 1) "Word" else "Words"} Selected",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        color = if (selectedIds.isNotEmpty()) DuoGreenDark else DuoGray,
                        modifier = Modifier.testTag("create_thema_selected_count")
                    )
                    TextButton(
                        onClick = onCancel,
                        enabled = !isSubmitting,
                        modifier = Modifier.testTag("create_thema_cancel_btn")
                    ) {
                        Text("Cancel", fontWeight = FontWeight.Bold)
                    }
                }

                Button(
                    onClick = {
                        showNameTouched = true
                        if (!canSubmit) return@Button
                        isSubmitting = true
                        submitError = null
                        onCreateThema(cleanLevel, themaName.trim(), selectedIds) { result ->
                            isSubmitting = false
                            if (result.success) {
                                onThemaCreated(result)
                            } else {
                                if (result.invalidatedIds.isNotEmpty()) {
                                    selectedIds = selectedIds - result.invalidatedIds
                                }
                                submitError = result.errorMessage ?: "Could not create Thema. Please try again."
                            }
                        }
                    },
                    enabled = canSubmit,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DuoGreen,
                        disabledContainerColor = if (isDark) DuoDarkBorder else DuoLightGray
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("create_thema_submit_btn")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Default.AddCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = "Create Thema",
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun AvailableVocabSelectionRow(
    vocab: VocabularyEntity,
    isSelected: Boolean,
    isDark: Boolean,
    onToggle: () -> Unit
) {
    val bgColor = if (isSelected) {
        DuoGreen.copy(alpha = 0.12f)
    } else {
        if (isDark) DuoDarkSurface else Color.White
    }
    val borderColor = if (isSelected) {
        DuoGreen
    } else {
        if (isDark) DuoDarkBorder else DuoLightGray
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(width = if (isSelected) 1.5.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(12.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag("create_thema_avail_row_${vocab.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = isSelected,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(
                checkedColor = DuoGreen,
                checkmarkColor = Color.White
            ),
            modifier = Modifier.testTag("create_thema_checkbox_${vocab.id}")
        )
        Spacer(modifier = Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = vocab.word,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    color = if (isDark) Color.White else DuoSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Selected",
                        tint = DuoGreen,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Surface(
                    color = DuoBlue.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = vocab.partOfSpeech.ifBlank { "Word" },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = DuoBlue,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            if (vocab.englishMeaning.isNotBlank()) {
                Text(
                    text = vocab.englishMeaning,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isDark) DuoDarkText else DuoSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (vocab.banglaMeaning.isNotBlank()) {
                Text(
                    text = vocab.banglaMeaning,
                    fontSize = 12.sp,
                    color = DuoGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Surface(
            color = if (isSelected) DuoGreen.copy(alpha = 0.16f) else (if (isDark) DuoDarkCard else DuoSoftGray),
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                text = if (isSelected) "✔️ Selected" else "Not Assigned",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) DuoGreenDark else DuoGray,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun BlockedAssignedVocabRow(
    item: AssignedThemaVocabItem,
    isDark: Boolean
) {
    val vocab = item.vocab
    val membershipSummary = remember(item.memberships) {
        item.memberships.joinToString(", ") { it.displayLabel }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(0.76f)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isDark) DuoDarkSurface.copy(alpha = 0.65f) else DuoSoftGray)
            .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag("create_thema_assigned_row_${vocab.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = false,
            onCheckedChange = {},
            enabled = false,
            modifier = Modifier.testTag("create_thema_blocked_checkbox_${vocab.id}")
        )
        Spacer(modifier = Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = vocab.word,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) DuoDarkText else DuoSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Surface(
                    color = DuoGray.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "${vocab.partOfSpeech.ifBlank { "Word" }} • ${vocab.cefrLevel}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DuoGray,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            if (vocab.englishMeaning.isNotBlank()) {
                Text(
                    text = vocab.englishMeaning,
                    fontSize = 12.sp,
                    color = DuoGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (vocab.banglaMeaning.isNotBlank()) {
                Text(
                    text = vocab.banglaMeaning,
                    fontSize = 12.sp,
                    color = DuoGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "Already assigned to: $membershipSummary",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = DuoOrange,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .background(DuoRed.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 3.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Block,
                contentDescription = "Cannot select",
                tint = DuoRed,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = "🚫 Cannot select",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = DuoRed
            )
        }
    }
}
