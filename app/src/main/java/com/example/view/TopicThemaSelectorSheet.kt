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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.database.ThemaEntity
import com.example.data.database.formatSerialNumber
import com.example.ui.theme.*
import com.example.viewmodel.RenameThemaResult

/**
 * Compact single-line Thema selector field shown on TopicPracticeScreen.
 * Prevents vertical scrolling through 30–50+ Thema cards while keeping Edit/Delete
 * accessible through a compact three-dot menu on the selected Thema.
 */
@Composable
fun CompactThemaSelectorField(
    selectedEntry: ThemaWithCount?,
    totalCount: Int,
    isDark: Boolean,
    onOpenSelector: () -> Unit,
    onEditThema: (ThemaWithCount) -> Unit,
    onDeleteThema: (ThemaWithCount) -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val numStr = selectedEntry?.let { formatSerialNumber(it.thema.themaNumber) }
    val cardTag = if (selectedEntry != null && numStr != null) {
        "topic_thema_card_${selectedEntry.thema.cefrLevel}_$numStr"
    } else {
        "topic_thema_selector_empty"
    }

    Surface(
        color = if (isDark) DuoDarkSurface else Color.White,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (selectedEntry != null) 1.5.dp else 1.dp,
            color = if (selectedEntry != null) DuoBlue.copy(alpha = 0.7f)
            else (if (isDark) DuoDarkBorder else DuoLightGray)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag(cardTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .clickable(onClick = onOpenSelector)
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                    .testTag("topic_thema_selector_field"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (selectedEntry != null && numStr != null) {
                        Text(
                            text = "${selectedEntry.thema.themaName} — Thema $numStr",
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp,
                            color = if (isDark) Color.White else DuoSlate,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${selectedEntry.wordCount} ${if (selectedEntry.wordCount == 1) "word" else "words"} • $totalCount available in ${selectedEntry.thema.cefrLevel}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = DuoGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = "Choose a Thema",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = DuoGray
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Open Thema selector",
                    tint = if (isDark) DuoDarkText else DuoSlate,
                    modifier = Modifier.size(22.dp)
                )
            }

            if (selectedEntry != null) {
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("selected_thema_menu_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Thema actions",
                            tint = if (isDark) DuoDarkText else DuoSlate,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (menuExpanded) {
                        DropdownMenu(
                            expanded = true,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = if (isDark) DuoDarkCard else Color.White
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Edit Thema",
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isDark) Color.White else DuoSlate
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = null,
                                        tint = DuoBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onEditThema(selectedEntry)
                                },
                                modifier = Modifier.testTag("selected_thema_edit_action")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Delete Thema",
                                        fontWeight = FontWeight.SemiBold,
                                        color = DuoRed
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = null,
                                        tint = DuoRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onDeleteThema(selectedEntry)
                                },
                                modifier = Modifier.testTag("selected_thema_delete_action")
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Searchable compact bottom sheet for choosing one Thema out of 5 or 50+ Themen
 * in the active CEFR Level, with per-row Edit & Delete three-dot menus.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemaSelectorBottomSheet(
    selectedLevel: String,
    validThemas: List<ThemaWithCount>,
    selectedThemaId: String?,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onSelectThema: (ThemaWithCount) -> Unit,
    onEditThema: (ThemaWithCount) -> Unit,
    onDeleteThema: (ThemaWithCount) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }

    val filteredThemas = remember(validThemas, searchQuery) {
        if (searchQuery.isBlank()) {
            validThemas
        } else {
            validThemas.filter { ThemaCreatorEngine.matchesThemaSearchQuery(it.thema, searchQuery) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (isDark) DuoDarkBg else Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        modifier = Modifier.testTag("thema_selector_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Select Thema",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isDark) Color.White else DuoSlate
                    )
                    Text(
                        text = "Level $selectedLevel • ${validThemas.size} ${if (validThemas.size == 1) "Thema" else "Themen"}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DuoGray
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("thema_selector_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close selector",
                        tint = DuoGray
                    )
                }
            }

            // Search Field (filters by Thema name & number)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search name or number (e.g. 02)...") },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search Themen",
                        tint = DuoGray
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.testTag("thema_selector_search_clear_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                                tint = DuoGray
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = DuoGreen,
                    unfocusedBorderColor = if (isDark) DuoDarkBorder else DuoLightGray
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("thema_selector_search_input")
            )

            // Filtered Thema List
            if (filteredThemas.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp)
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (searchQuery.isBlank()) {
                                "No Themen available for Level $selectedLevel."
                            } else {
                                "No Themen match \"$searchQuery\""
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) DuoDarkText else DuoSlate
                        )
                        if (searchQuery.isNotBlank()) {
                            Text(
                                text = "Try searching by Thema name or number.",
                                fontSize = 11.sp,
                                color = DuoGray
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .testTag("thema_selector_list"),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    items(
                        items = filteredThemas,
                        key = { it.thema.themaId }
                    ) { entry ->
                        val isSelected = entry.thema.themaId == selectedThemaId
                        val numStr = formatSerialNumber(entry.thema.themaNumber)
                        var rowMenuExpanded by remember(entry.thema.themaId) { mutableStateOf(false) }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) DuoBlue.copy(alpha = if (isDark) 0.22f else 0.12f)
                                    else (if (isDark) DuoDarkCard else DuoSoftGray)
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) DuoBlue
                                    else (if (isDark) DuoDarkBorder else DuoLightGray),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelectThema(entry) }
                                .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp)
                                .testTag("thema_option_row_${entry.thema.cefrLevel}_$numStr"),
                            verticalAlignment = Alignment.CenterVertically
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.thema.themaName,
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold,
                                    color = if (isDark) Color.White else DuoSlate,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${entry.wordCount} ${if (entry.wordCount == 1) "word" else "words"}",
                                    fontSize = 11.sp,
                                    color = DuoGray
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = DuoBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { rowMenuExpanded = true },
                                    modifier = Modifier.testTag("thema_option_menu_${entry.thema.cefrLevel}_$numStr")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "Actions for ${entry.thema.themaName}",
                                        tint = DuoGray,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (rowMenuExpanded) {
                                    DropdownMenu(
                                        expanded = true,
                                        onDismissRequest = { rowMenuExpanded = false },
                                        containerColor = if (isDark) DuoDarkCard else Color.White
                                    ) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "Edit Thema",
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isDark) Color.White else DuoSlate
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = null,
                                                    tint = DuoBlue,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            onClick = {
                                                rowMenuExpanded = false
                                                onEditThema(entry)
                                            },
                                            modifier = Modifier.testTag("thema_option_edit_${entry.thema.cefrLevel}_$numStr")
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "Delete Thema",
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = DuoRed
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = null,
                                                    tint = DuoRed,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            onClick = {
                                                rowMenuExpanded = false
                                                onDeleteThema(entry)
                                            },
                                            modifier = Modifier.testTag("thema_option_delete_${entry.thema.cefrLevel}_$numStr")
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
}

/**
 * Dialog to rename an existing Thema without altering its ID, Level, or Thema number.
 */
@Composable
fun EditThemaNameDialog(
    target: ThemaWithCount,
    allThemas: List<ThemaEntity>,
    isDark: Boolean,
    onSave: (thema: ThemaEntity, newName: String, onResult: (RenameThemaResult) -> Unit) -> Unit,
    onSuccess: (RenameThemaResult) -> Unit,
    onDismiss: () -> Unit
) {
    var nameInput by remember(target.thema.themaId) { mutableStateOf(target.thema.themaName) }
    var isSaving by remember(target.thema.themaId) { mutableStateOf(false) }
    var submitError by remember(target.thema.themaId) { mutableStateOf<String?>(null) }

    val validationError = remember(allThemas, target.thema, nameInput) {
        ThemaCreatorEngine.validateThemaNameForRename(
            allThemas = allThemas,
            themaToRename = target.thema,
            newName = nameInput
        )
    }
    val effectiveError = submitError ?: validationError
    val numStr = formatSerialNumber(target.thema.themaNumber)

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = if (isDark) DuoDarkCard else DuoSoftGray,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, if (isDark) DuoDarkBorder else DuoLightGray),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .testTag("edit_thema_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Edit Thema",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    color = if (isDark) Color.White else DuoSlate
                )

                Surface(
                    color = DuoBlue.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "Level ${target.thema.cefrLevel} • Thema $numStr • ${target.wordCount} ${if (target.wordCount == 1) "word" else "words"}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DuoBlue,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Thema Name",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) DuoDarkText else DuoSlate
                    )

                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = {
                            nameInput = it
                            submitError = null
                        },
                        placeholder = { Text("Enter Thema name...") },
                        singleLine = true,
                        isError = effectiveError != null,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_thema_name_input")
                    )

                    if (effectiveError != null) {
                        Text(
                            text = effectiveError,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = DuoRed,
                            modifier = Modifier.testTag("edit_thema_name_error")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("cancel_edit_thema_btn")
                    ) {
                        Text("Cancel", fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = !isSaving && validationError == null,
                        onClick = {
                            if (validationError != null || isSaving) return@Button
                            isSaving = true
                            submitError = null
                            onSave(target.thema, nameInput.trim()) { result ->
                                isSaving = false
                                if (result.success) {
                                    onSuccess(result)
                                } else {
                                    submitError = result.errorMessage ?: "Could not rename Thema."
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DuoGreen),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("confirm_edit_thema_btn")
                    ) {
                        Text(
                            text = if (isSaving) "Saving..." else "Save",
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

/**
 * Confirmation dialog for safely deleting a Thema grouping without removing vocabulary records.
 */
@Composable
fun DeleteThemaConfirmDialog(
    target: ThemaWithCount,
    isDark: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val numStr = formatSerialNumber(target.thema.themaNumber)
    val wordLabel = "${target.wordCount} ${if (target.wordCount == 1) "word" else "words"}"
    AlertDialog(
        onDismissRequest = onDismiss,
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
                text = "Remove Thema $numStr — ${target.thema.themaName} (${target.thema.cefrLevel}, $wordLabel)?\n\nYour vocabulary words, Learned Vocabulary serial numbering, and Existing Practice data will stay completely intact.",
                fontSize = 13.sp,
                color = if (isDark) DuoDarkText else DuoSlate,
                modifier = Modifier.testTag("delete_thema_dialog_message")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = DuoRed),
                modifier = Modifier.testTag("confirm_delete_thema_btn")
            ) {
                Text("Delete Thema", fontWeight = FontWeight.Black, color = Color.White)
            }
        }
    )
}
