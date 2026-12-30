package com.example.view

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.FolderEntity
import com.example.data.database.NoteBlock
import com.example.data.database.NoteEntity
import com.example.data.database.NoteSerializer
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalAnimationApi::class)
@Composable
fun StudyWorkspaceScreen(viewModel: GermanLingoViewModel) {
    val allFolders by viewModel.allFolders.collectAsState()
    val allNotes by viewModel.allNotes.collectAsState()
    val firebaseUser by viewModel.firebaseUser.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedFolderId by remember { mutableStateOf<String?>(null) } // null = folders list, "all" = all notes, "favorites" = favorites, otherwise folderId
    var editingNoteId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(editingNoteId) {
        viewModel.setActiveNoteId(editingNoteId)
    }

    // Dialog state
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var runningFolderRenameId by remember { mutableStateOf<String?>(null) }
    var folderInputText by remember { mutableStateOf("") }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val currentUserId = firebaseUser?.uid ?: ""

    // Filtered folders by search query
    val foldersFiltered by remember {
        derivedStateOf {
            allFolders.filter { folder ->
                // Match current logged in user or local
                (folder.userId == currentUserId) &&
                (searchQuery.isBlank() || folder.name.contains(searchQuery, ignoreCase = true))
            }
        }
    }

    // Filtered notes by folder selection and search query
    val notesFiltered by remember {
        derivedStateOf {
            allNotes.filter { note ->
                val userMatch = (note.userId == currentUserId)
                val folderMatch = when (selectedFolderId) {
                    null -> false
                    "all" -> true
                    "favorites" -> note.isFavorite
                    else -> note.folderId == selectedFolderId
                }
                val searchMatch = searchQuery.isBlank() || 
                    note.title.contains(searchQuery, ignoreCase = true) ||
                    note.content.contains(searchQuery, ignoreCase = true)

                userMatch && folderMatch && searchMatch
            }
        }
    }

    Scaffold(
        containerColor = themeBgColor,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = when {
                                editingNoteId != null -> "Edit Note"
                                selectedFolderId == "all" -> "All Study Notes"
                                selectedFolderId == "favorites" -> "Favorite Notes"
                                selectedFolderId != null -> {
                                    allFolders.find { it.id == selectedFolderId }?.name ?: "Folder Notes"
                                }
                                else -> "Study Workspace"
                            },
                            fontWeight = FontWeight.Black,
                            fontSize = 20.sp,
                            color = themeTextColor
                        )
                    },
                    navigationIcon = {
                        if (editingNoteId != null || selectedFolderId != null) {
                            IconButton(
                                onClick = {
                                    if (editingNoteId != null) {
                                        editingNoteId = null
                                    } else {
                                        selectedFolderId = null
                                    }
                                },
                                modifier = Modifier.testTag("workspace_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = DuoBlue)
                            }
                        } else {
                            IconButton(onClick = { /* Toggle main drawer if needed */ }) {
                                Icon(Icons.Default.FolderOpen, contentDescription = "Workspace Icon", tint = DuoBlue)
                            }
                        }
                    },
                    actions = {
                        if (editingNoteId == null && selectedFolderId == null) {
                            IconButton(
                                onClick = {
                                    folderInputText = ""
                                    showCreateFolderDialog = true
                                },
                                modifier = Modifier.testTag("add_folder_button")
                            ) {
                                Icon(Icons.Default.CreateNewFolder, contentDescription = "New Folder", tint = DuoGreen)
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = themeBgColor,
                        titleContentColor = themeTextColor
                    )
                )

                if (editingNoteId == null) {
                    // Search Bar
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("search_workspace_input"),
                        placeholder = { Text("Search folders and notes content...", color = DuoGray, fontSize = 14.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = DuoGray) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear", tint = DuoGray)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = themeCardBgColor,
                            unfocusedContainerColor = themeBgColor,
                            focusedBorderColor = DuoBlue,
                            unfocusedBorderColor = themeBorderColor,
                            focusedTextColor = themeTextColor,
                            unfocusedTextColor = themeTextColor
                        )
                    )
                }
            }
        },
        floatingActionButton = {
            if (editingNoteId == null && selectedFolderId != null) {
                FloatingActionButton(
                    onClick = {
                        // Create note inside currently selected active folder
                        val targetFolder = selectedFolderId ?: "root"
                        // Seed default block structure for high-end typing assistance
                        val initialBlocks = listOf(
                            NoteBlock(type = "TEXT", text = "Start writing your grammar summary, memory aid, or exercises here! Use formatting options below.")
                        )
                        viewModel.createNote(
                            folderId = targetFolder,
                            title = "Untitled Note",
                            contentBlocks = initialBlocks
                        )
                        // Trigger immediate opening of newly created notes
                        scope.launch {
                            delay(200) // allow db sync insertion delay
                            val sortedUserNotes = allNotes.filter { it.userId == currentUserId && it.folderId == targetFolder }
                            if (sortedUserNotes.isNotEmpty()) {
                                editingNoteId = sortedUserNotes.first().id
                            } else if (allNotes.isNotEmpty()) {
                                editingNoteId = allNotes.first { it.userId == currentUserId }.id
                            }
                        }
                    },
                    containerColor = DuoGreen,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("add_note_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Note")
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                // 1. Note editor
                editingNoteId != null -> {
                    val activeNoteId = editingNoteId!!
                    val noteObj = allNotes.find { it.id == activeNoteId }
                    if (noteObj != null) {
                        NoteEditorView(
                            note = noteObj,
                            onSave = { updatedTitle, updatedBlocks ->
                                viewModel.updateNote(activeNoteId, updatedTitle, updatedBlocks)
                            },
                            onClose = { editingNoteId = null },
                            onTogglePin = { viewModel.toggleNotePinned(activeNoteId) },
                            onToggleFavorite = { viewModel.toggleNoteFavorite(activeNoteId) },
                            onDelete = {
                                viewModel.deleteNote(activeNoteId)
                                editingNoteId = null
                            }
                        )
                    } else {
                        // fallback if note is deleted
                        editingNoteId = null
                    }
                }

                // 2. Folder notes list view
                selectedFolderId != null -> {
                    NotesListView(
                        notes = notesFiltered,
                        folderName = when (selectedFolderId) {
                            "all" -> "All Study Notes"
                            "favorites" -> "Favorites"
                            else -> allFolders.find { it.id == selectedFolderId }?.name ?: "Notes"
                        },
                        onNoteClick = { noteId -> editingNoteId = noteId },
                        onDeleteNote = { noteId -> viewModel.deleteNote(noteId) },
                        onTogglePin = { noteId -> viewModel.toggleNotePinned(noteId) },
                        onToggleFavorite = { noteId -> viewModel.toggleNoteFavorite(noteId) }
                    )
                }

                // 3. Folders overview list view
                else -> {
                    FoldersOverview(
                        folders = foldersFiltered,
                        notesList = allNotes.filter { it.userId == currentUserId },
                        onFolderSelect = { folderId -> selectedFolderId = folderId },
                        onRenameFolder = { folderId, currentName ->
                            folderInputText = currentName
                            runningFolderRenameId = folderId
                        },
                        onDeleteFolder = { folderId ->
                            viewModel.deleteFolder(folderId)
                        }
                    )
                }
            }
        }
    }

    // CREATE FOLDER DIALOG
    if (showCreateFolderDialog) {
        AlertDialog(
            modifier = Modifier.dialogFadeScale(),
            onDismissRequest = { showCreateFolderDialog = false },
            containerColor = themeCardBgColor,
            title = { Text("Create Study Folder", color = themeTextColor, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = folderInputText,
                    onValueChange = { folderInputText = it },
                    placeholder = { Text("e.g. Grammar Rules, Important Verbs", color = DuoGray) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = themeTextColor,
                        unfocusedTextColor = themeTextColor,
                        focusedBorderColor = DuoBlue,
                        unfocusedBorderColor = themeBorderColor
                    ),
                    modifier = Modifier.testTag("folder_dialog_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (folderInputText.isNotBlank()) {
                            viewModel.createFolder(folderInputText.trim())
                            folderInputText = ""
                            showCreateFolderDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DuoGreen),
                    modifier = Modifier.testTag("folder_dialog_confirm")
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) {
                    Text("Cancel", color = DuoGray)
                }
            }
        )
    }

    // RENAME FOLDER DIALOG
    if (runningFolderRenameId != null) {
        AlertDialog(
            modifier = Modifier.dialogFadeScale(),
            onDismissRequest = { runningFolderRenameId = null },
            containerColor = themeCardBgColor,
            title = { Text("Rename Study Folder", color = themeTextColor, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = folderInputText,
                    onValueChange = { folderInputText = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = themeTextColor,
                        unfocusedTextColor = themeTextColor,
                        focusedBorderColor = DuoBlue,
                        unfocusedBorderColor = themeBorderColor
                    ),
                    modifier = Modifier.testTag("folder_rename_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val folderId = runningFolderRenameId
                        if (folderId != null && folderInputText.isNotBlank()) {
                            viewModel.renameFolder(folderId, folderInputText.trim())
                            folderInputText = ""
                            runningFolderRenameId = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DuoGreen)
                ) {
                    Text("Rename")
                }
            },
            dismissButton = {
                TextButton(onClick = { runningFolderRenameId = null }) {
                    Text("Cancel", color = DuoGray)
                }
            }
        )
    }
}

@Composable
fun FoldersOverview(
    folders: List<FolderEntity>,
    notesList: List<NoteEntity>,
    onFolderSelect: (String) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onDeleteFolder: (String) -> Unit
) {
    val timeFormat = remember { SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()) }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Quick Access Filters for all notes and favorites
        item {
            Text(
                text = "QUICK STUDY DECK ACCESS",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = DuoGray,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Card for All Notes
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onFolderSelect("all") }
                        .testTag("all_notes_quick_deck"),
                    colors = CardDefaults.cardColors(containerColor = themeCardBgColor),
                    border = BorderStroke(1.dp, themeBorderColor)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(DuoBlue.copy(alpha = 0.15f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Notes, contentDescription = "All Notes", tint = DuoBlue)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("All Notes", color = themeTextColor, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("${notesList.size} Notes", color = DuoGray, fontSize = 12.sp)
                        }
                    }
                }

                // Card for Favorites
                val favoriteCount = notesList.count { it.isFavorite }
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onFolderSelect("favorites") }
                        .testTag("favorites_quick_deck"),
                    colors = CardDefaults.cardColors(containerColor = themeCardBgColor),
                    border = BorderStroke(1.dp, themeBorderColor)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(DuoOrange.copy(alpha = 0.15f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Star, contentDescription = "Favorite Notes", tint = DuoOrange)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Favorites", color = themeTextColor, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("$favoriteCount Pinned", color = DuoGray, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "YOUR STUDY FOLDERS",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = DuoGray,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        if (folders.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Default.FolderOpen,
                            contentDescription = "Empty folders",
                            tint = themeBorderColor,
                            modifier = Modifier.size(56.dp)
                        )
                        Text(
                            text = "No study folders found",
                            color = DuoGray,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Tap the top folder icon to create your first learning hub!",
                            color = DuoGray,
                            textAlign = TextAlign.Center,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 32.dp)
                        )
                        // Easy Default suggestions buttons
                        Text(
                            text = "Or quickly initialize a default:",
                            color = DuoGray,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 16.dp)
                        )
                    }
                }
            }
        } else {
            items(
                items = folders,
                key = { it.id },
                contentType = { "study_folder" }
            ) { folder ->
                val noteCount = notesList.count { it.folderId == folder.id }
                val updatedDateStr = timeFormat.format(Date(folder.updatedAt))

                Card(
                    modifier = Modifier
                        .animateItemAppearance(key = "folder_${folder.id}")
                        .fillMaxWidth()
                        .clickable { onFolderSelect(folder.id) }
                        .testTag("folder_item_${folder.id}"),
                    colors = CardDefaults.cardColors(containerColor = themeCardBgColor),
                    border = BorderStroke(1.dp, themeBorderColor)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(DuoGreen.copy(alpha = 0.15f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Folder, contentDescription = "Folder", tint = DuoGreen)
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(
                                    text = folder.name,
                                    color = themeTextColor,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp
                                )
                                Text(
                                    text = "$noteCount notes  •  Updated $updatedDateStr",
                                    color = DuoGray,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Row {
                            IconButton(onClick = { onRenameFolder(folder.id, folder.name) }) {
                                Icon(Icons.Default.Edit, contentDescription = "Rename", tint = DuoGray, modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = { onDeleteFolder(folder.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = DuoRed, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotesListView(
    notes: List<NoteEntity>,
    folderName: String,
    onNoteClick: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleFavorite: (String) -> Unit
) {
    val timeFormat = remember { SimpleDateFormat("MMM dd, h:mm a", Locale.getDefault()) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = folderName.uppercase(),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = DuoGray,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(bottom = 12.dp, start = 4.dp)
        )

        if (notes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.EditNote,
                        contentDescription = "Empty notes",
                        tint = themeBorderColor,
                        modifier = Modifier.size(64.dp)
                    )
                    Text(
                        text = "Folder is completely empty",
                        color = DuoGray,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        text = "Tap the primary '+' button below to add your first smart study guide here!",
                        color = DuoGray,
                        textAlign = TextAlign.Center,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = notes,
                    key = { it.id },
                    contentType = { "study_note" }
                ) { note ->
                    val dateFormatted = timeFormat.format(Date(note.updatedAt))

                    Card(
                        modifier = Modifier
                            .animateItemAppearance(key = "note_${note.id}")
                            .fillMaxWidth()
                            .clickable { onNoteClick(note.id) }
                            .testTag("note_item_${note.id}"),
                        colors = CardDefaults.cardColors(containerColor = themeCardBgColor),
                        border = BorderStroke(
                            1.dp,
                            if (note.isPinned) DuoBlue.copy(alpha = 0.5f) else themeBorderColor
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (note.isPinned) {
                                            Icon(
                                                Icons.Default.PushPin,
                                                contentDescription = "Pinned",
                                                tint = DuoBlue,
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .padding(end = 4.dp)
                                            )
                                        }
                                        Text(
                                            text = note.title,
                                            color = themeTextColor,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            maxLines = 1
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Saved $dateFormatted",
                                        color = DuoGray,
                                        fontSize = 11.sp
                                    )
                                }

                                Row {
                                    IconButton(
                                        onClick = { onTogglePin(note.id) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.PushPin,
                                            contentDescription = "Toggle Pin",
                                            tint = if (note.isPinned) DuoBlue else DuoGray,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onToggleFavorite(note.id) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Star,
                                            contentDescription = "Toggle Favorite",
                                            tint = if (note.isFavorite) DuoOrange else DuoGray,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteNote(note.id) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete Note",
                                            tint = DuoRed,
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
}

@Composable
fun NoteEditorView(
    note: NoteEntity,
    onSave: (String, List<NoteBlock>) -> Unit,
    onClose: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    var title by remember { mutableStateOf(note.title) }
    val blocks = remember { mutableStateListOf<NoteBlock>() }
    var isEditMode by remember { mutableStateOf(false) } // Default to false (Reader Mode)

    // Initialize list states correctly
    LaunchedEffect(note.id) {
        val loaded = NoteSerializer.deserializeBlocks(note.content)
        blocks.clear()
        if (loaded.isEmpty()) {
            blocks.add(NoteBlock(type = "TEXT", text = ""))
        } else {
            blocks.addAll(loaded)
        }
    }

    // Auto-save logic utilizing debounced typing updates
    LaunchedEffect(title, blocks.toList()) {
        delay(1500) // 1.5 second debounced interval
        onSave(title, blocks.toList())
    }

    var activeBlockIndex by remember { mutableStateOf(-1) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        if (!isEditMode) {
            // ================== READER MODE HEADER ==================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = {
                        onSave(title, blocks.toList())
                        onClose()
                    },
                    modifier = Modifier.testTag("read_mode_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = DuoBlue,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Text(
                    text = "IMMERSIVE READER",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    color = DuoBlue,
                    letterSpacing = 1.5.sp
                )

                IconButton(
                    onClick = { isEditMode = true },
                    modifier = Modifier.testTag("read_mode_edit_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit Note",
                        tint = DuoBlue,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Bold Title Display in Reader Mode
            Text(
                text = if (title.isBlank()) "Untitled Note" else title,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                color = themeTextColor,
                lineHeight = 32.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            )

            Divider(
                color = themeBorderColor,
                thickness = 1.dp,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
            )

            // READER MODE BODY (Clean, distraction-free study text layout)
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 24.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                itemsIndexed(blocks, key = { _, block -> block.id }) { index, block ->
                    if (block.type == "TABLE") {
                        RenderReadTableBlock(block = block)
                    } else {
                        RenderReadBlock(block = block, index = index)
                    }
                }
                item {
                    Spacer(modifier = Modifier.height(60.dp))
                }
            }
        } else {
            // ================== EDIT MODE HEADER ==================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = {
                        onSave(title, blocks.toList())
                        isEditMode = false // save & transition back to Reader Mode first
                    },
                    modifier = Modifier.testTag("save_note_header_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = DuoBlue, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save & Read", color = DuoBlue, fontWeight = FontWeight.Bold)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { isEditMode = false },
                        modifier = Modifier.testTag("toggle_read_mode_button")
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = "Reader Mode", tint = DuoBlue)
                    }
                    IconButton(onClick = onTogglePin) {
                        Icon(Icons.Default.PushPin, contentDescription = "Pin Note", tint = if (note.isPinned) DuoBlue else DuoGray)
                    }
                    IconButton(onClick = onToggleFavorite) {
                        Icon(Icons.Default.Star, contentDescription = "Favorite Note", tint = if (note.isFavorite) DuoOrange else DuoGray)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Note", tint = DuoRed)
                    }
                }
            }

            // Title Input Area
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text("Note Title...", fontSize = 20.sp, color = DuoGray) },
                textStyle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Black, color = themeTextColor),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = themeTextColor,
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    disabledBorderColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("note_title_input")
            )

            Divider(color = themeBorderColor, thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))

            // Auto-save Indicator Badge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(DuoGreen, CircleShape)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Auto-saved offline", color = DuoGray, fontSize = 11.sp)
            }

            // SCROLLABLE LIST OF CONTENT BLOCKS (EDITABLE)
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                itemsIndexed(blocks, key = { _, block -> block.id }) { index, block ->
                    val isActive = (index == activeBlockIndex)

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                activeBlockIndex = index
                            },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isActive) themeSurfaceColor else Color.Transparent
                        ),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isActive) DuoBlue.copy(alpha = 0.4f) else Color.Transparent
                        )
                    ) {
                        Box(modifier = Modifier.padding(8.dp)) {
                            when (block.type) {
                                "TEXT", "QUOTE", "BULLET", "NUMBERED" -> {
                                    RenderTextBlock(
                                        block = block,
                                        index = index,
                                        onTextChange = { txt ->
                                            blocks[index] = block.copy(text = txt)
                                            activeBlockIndex = index
                                        },
                                        onClick = { activeBlockIndex = index }
                                    )
                                }
                                "TABLE" -> {
                                    RenderTableBlock(
                                        block = block,
                                        onTableChange = { rows ->
                                            blocks[index] = block.copy(tableRows = rows)
                                            activeBlockIndex = index
                                        },
                                        onClick = { activeBlockIndex = index }
                                    )
                                }
                            }
                        }
                    }
                }

                // Margin bottom
                item {
                    Spacer(modifier = Modifier.height(80.dp))
                }
            }

            // CONTROL FORMATTING TOOLBAR FOR SELECTED BLOCK
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(themeCardBgColor)
                    .border(BorderStroke(1.dp, themeBorderColor))
            ) {
                // Horizontal block selectors
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Add Block:", color = DuoGray, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 4.dp))
                    
                    Button(
                        onClick = {
                            val newB = NoteBlock(type = "TEXT", text = "")
                            blocks.add(newB)
                            activeBlockIndex = blocks.size - 1
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = themeSurfaceColor),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Default.TextFields, contentDescription = null, modifier = Modifier.size(16.dp), tint = themeTextColor)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Paragraph", color = themeTextColor, fontSize = 12.sp)
                    }

                    Button(
                        onClick = {
                            val newB = NoteBlock(type = "BULLET", text = "")
                            blocks.add(newB)
                            activeBlockIndex = blocks.size - 1
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = themeSurfaceColor),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Default.FormatListBulleted, contentDescription = null, modifier = Modifier.size(16.dp), tint = themeTextColor)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Bullet List", color = themeTextColor, fontSize = 12.sp)
                    }

                    Button(
                        onClick = {
                            val newB = NoteBlock(type = "NUMBERED", text = "")
                            blocks.add(newB)
                            activeBlockIndex = blocks.size - 1
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = themeSurfaceColor),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Default.FormatListNumbered, contentDescription = null, modifier = Modifier.size(16.dp), tint = themeTextColor)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Numbered List", color = themeTextColor, fontSize = 12.sp)
                    }

                    Button(
                        onClick = {
                            val newB = NoteBlock(type = "QUOTE", text = "")
                            blocks.add(newB)
                            activeBlockIndex = blocks.size - 1
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = themeSurfaceColor),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Default.FormatQuote, contentDescription = null, modifier = Modifier.size(16.dp), tint = themeTextColor)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Quote Block", color = themeTextColor, fontSize = 12.sp)
                    }

                    Button(
                        onClick = {
                            val initialRows = listOf(
                                listOf("Verb", "English", "Case"),
                                listOf("helfen", "help", "Dativ"),
                                listOf("glauben", "believe", "Dativ")
                            )
                            val newB = NoteBlock(type = "TABLE", tableRows = initialRows)
                            blocks.add(newB)
                            activeBlockIndex = blocks.size - 1
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = themeSurfaceColor),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("toolbar_add_table_button")
                    ) {
                        Icon(Icons.Default.BackupTable, contentDescription = null, modifier = Modifier.size(16.dp), tint = themeTextColor)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Table (3x3)", color = themeTextColor, fontSize = 12.sp)
                    }
                }

                // Rich Editor Formatting Options for Currently Focused Block
                if (activeBlockIndex in 0 until blocks.size) {
                    val block = blocks[activeBlockIndex]

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Style Active:", color = DuoBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)

                            // Delete active block
                            IconButton(onClick = {
                                if (blocks.size > 1) {
                                    blocks.removeAt(activeBlockIndex)
                                    activeBlockIndex = -1
                                }
                            }) {
                                Icon(Icons.Default.DeleteForever, contentDescription = "Delete Block", tint = DuoRed)
                            }

                            // Bold
                            IconButton(
                                onClick = {
                                    blocks[activeBlockIndex] = block.copy(isBold = !block.isBold)
                                }
                            ) {
                                Text(
                                    "B",
                                    fontWeight = FontWeight.Bold,
                                    color = if (block.isBold) DuoBlue else DuoGray
                                )
                            }

                            // Italic
                            IconButton(
                                onClick = {
                                    blocks[activeBlockIndex] = block.copy(isItalic = !block.isItalic)
                                }
                            ) {
                                Text(
                                    "I",
                                    fontStyle = FontStyle.Italic,
                                    color = if (block.isItalic) DuoBlue else DuoGray
                                )
                            }

                            // Underline
                            IconButton(
                                onClick = {
                                    blocks[activeBlockIndex] = block.copy(isUnderline = !block.isUnderline)
                                }
                            ) {
                                Text(
                                    "U",
                                    textDecoration = TextDecoration.Underline,
                                    color = if (block.isUnderline) DuoBlue else DuoGray
                                )
                            }

                            // Font size adjustment range values
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = {
                                    val size = maxOf(12, block.fontSize - 2)
                                    blocks[activeBlockIndex] = block.copy(fontSize = size)
                                }) {
                                    Icon(Icons.Default.TextRotationAngleup, contentDescription = "Smaller", tint = DuoGray, modifier = Modifier.size(16.dp))
                                }
                                Text("${block.fontSize}", color = themeTextColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                IconButton(onClick = {
                                    val size = minOf(36, block.fontSize + 2)
                                    blocks[activeBlockIndex] = block.copy(fontSize = size)
                                }) {
                                    Icon(Icons.Default.TextRotationDown, contentDescription = "Larger", tint = DuoGray, modifier = Modifier.size(16.dp))
                                }
                            }

                            // Alignment modes
                            val alignments = listOf("LEFT", "CENTER", "RIGHT")
                            alignments.forEach { align ->
                                IconButton(
                                    onClick = {
                                        blocks[activeBlockIndex] = block.copy(alignment = align)
                                    }
                                ) {
                                    Icon(
                                        imageVector = when (align) {
                                            "CENTER" -> Icons.Default.FormatAlignCenter
                                            "RIGHT" -> Icons.Default.FormatAlignRight
                                            else -> Icons.Default.FormatAlignLeft
                                        },
                                        contentDescription = align,
                                        tint = if (block.alignment == align) DuoBlue else DuoGray,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        // Text & Highlighter Color Pickers
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Text color picker
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Color: ", color = DuoGray, fontSize = 11.sp)
                                val colors = listOf("DEFAULT", "GREEN", "BLUE", "ORANGE", "RED", "YELLOW")
                                colors.forEach { cName ->
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .padding(horizontal = 2.dp)
                                            .background(
                                                color = when (cName) {
                                                    "GREEN" -> DuoGreen
                                                    "BLUE" -> DuoBlue
                                                    "ORANGE" -> DuoOrange
                                                    "RED" -> DuoRed
                                                    "YELLOW" -> DuoYellow
                                                    else -> themeTextColor
                                                },
                                                shape = CircleShape
                                            )
                                            .border(
                                                width = 1.dp,
                                                color = if (block.textColor == cName) DuoBlue else Color.Transparent,
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                blocks[activeBlockIndex] = block.copy(textColor = cName)
                                            }
                                    )
                                }
                            }

                            // Highlight color picker
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Highlight: ", color = DuoGray, fontSize = 11.sp)
                                val highlights = listOf("NONE", "YELLOW", "GREEN", "BLUE", "RED")
                                highlights.forEach { hName ->
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .padding(horizontal = 2.dp)
                                            .border(1.dp, DuoGray, CircleShape)
                                            .background(
                                                color = when (hName) {
                                                    "YELLOW" -> DuoYellow.copy(alpha = 0.5f)
                                                    "GREEN" -> DuoGreen.copy(alpha = 0.5f)
                                                    "BLUE" -> DuoBlue.copy(alpha = 0.5f)
                                                    "RED" -> DuoRed.copy(alpha = 0.5f)
                                                    else -> Color.Transparent
                                                },
                                                shape = CircleShape
                                            )
                                            .border(
                                                width = 1.dp,
                                                color = if (block.highlightColor == hName) DuoBlue else Color.Transparent,
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                blocks[activeBlockIndex] = block.copy(highlightColor = hName)
                                            }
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
fun RenderReadBlock(
    block: NoteBlock,
    index: Int
) {
    val blockWeight = if (block.isBold) FontWeight.Bold else FontWeight.Normal
    val blockStyle = if (block.isItalic) FontStyle.Italic else FontStyle.Normal
    val blockDecoration = if (block.isUnderline) TextDecoration.Underline else TextDecoration.None
    val blockAlign = when (block.alignment) {
        "CENTER" -> TextAlign.Center
        "RIGHT" -> TextAlign.Right
        else -> TextAlign.Left
    }
    val blockColor = when (block.textColor) {
        "GREEN" -> DuoGreen
        "BLUE" -> DuoBlue
        "ORANGE" -> DuoOrange
        "RED" -> DuoRed
        "YELLOW" -> DuoYellow
        else -> themeTextColor
    }
    val highlightColor = when (block.highlightColor) {
        "YELLOW" -> DuoYellow.copy(alpha = 0.25f)
        "GREEN" -> DuoGreen.copy(alpha = 0.25f)
        "BLUE" -> DuoBlue.copy(alpha = 0.25f)
        "RED" -> DuoRed.copy(alpha = 0.25f)
        else -> Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(color = highlightColor, shape = RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Leading indicators for bullet/numbered/quote lists
        when (block.type) {
            "BULLET" -> {
                Text(
                    " • ",
                    color = DuoBlue,
                    fontSize = block.fontSize.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            "NUMBERED" -> {
                Text(
                    "${index + 1}. ",
                    color = DuoBlue,
                    fontSize = block.fontSize.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            "QUOTE" -> {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(28.dp)
                        .background(DuoOrange, RoundedCornerShape(2.dp))
                )
                Spacer(modifier = Modifier.width(12.dp))
            }
        }

        Text(
            text = block.text,
            fontSize = block.fontSize.sp,
            fontWeight = blockWeight,
            fontStyle = blockStyle,
            textDecoration = blockDecoration,
            textAlign = blockAlign,
            color = blockColor,
            lineHeight = (block.fontSize * 1.5).sp, // high-end readability
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun RenderReadTableBlock(
    block: NoteBlock
) {
    val rows = block.tableRows
    if (rows.isEmpty()) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(BorderStroke(1.dp, themeBorderColor), RoundedCornerShape(12.dp))
            .background(themeCardBgColor)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Vocabulary Table", color = DuoBlue, fontWeight = FontWeight.Bold, fontSize = 13.sp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            rows.forEachIndexed { rowIndex, row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    row.forEachIndexed { colIndex, cellValue ->
                        Box(
                            modifier = Modifier
                                .width(130.dp)
                                .background(
                                    color = if (rowIndex == 0) DuoBlue.copy(alpha = 0.15f) else themeSurfaceColor,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .border(
                                    BorderStroke(
                                        1.dp,
                                        if (rowIndex == 0) DuoBlue else themeBorderColor
                                    ),
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = cellValue,
                                fontSize = 14.sp,
                                fontWeight = if (rowIndex == 0) FontWeight.Bold else FontWeight.Normal,
                                color = if (rowIndex == 0) DuoBlue else themeTextColor,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RenderTextBlock(
    block: NoteBlock,
    index: Int,
    onTextChange: (String) -> Unit,
    onClick: () -> Unit
) {
    val blockWeight = if (block.isBold) FontWeight.Bold else FontWeight.Normal
    val blockStyle = if (block.isItalic) FontStyle.Italic else FontStyle.Normal
    val blockDecoration = if (block.isUnderline) TextDecoration.Underline else TextDecoration.None
    val blockAlign = when (block.alignment) {
        "CENTER" -> TextAlign.Center
        "RIGHT" -> TextAlign.Right
        else -> TextAlign.Left
    }
    val blockColor = when (block.textColor) {
        "GREEN" -> DuoGreen
        "BLUE" -> DuoBlue
        "ORANGE" -> DuoOrange
        "RED" -> DuoRed
        "YELLOW" -> DuoYellow
        else -> themeTextColor
    }
    val highlightColor = when (block.highlightColor) {
        "YELLOW" -> DuoYellow.copy(alpha = 0.25f)
        "GREEN" -> DuoGreen.copy(alpha = 0.25f)
        "BLUE" -> DuoBlue.copy(alpha = 0.25f)
        "RED" -> DuoRed.copy(alpha = 0.25f)
        else -> Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .background(color = highlightColor, shape = RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Leading indicators for bullet/numbered/quote lists
        when (block.type) {
            "BULLET" -> {
                Text(
                    " • ",
                    color = DuoBlue,
                    fontSize = block.fontSize.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
            "NUMBERED" -> {
                Text(
                    "${index + 1}. ",
                    color = DuoBlue,
                    fontSize = block.fontSize.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
            "QUOTE" -> {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(28.dp)
                        .background(DuoOrange, RoundedCornerShape(2.dp))
                        .padding(end = 8.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
        }

        // Custom Styled BasicTextField
        BasicTextField(
            value = block.text,
            onValueChange = onTextChange,
            textStyle = TextStyle(
                fontSize = block.fontSize.sp,
                fontWeight = blockWeight,
                fontStyle = blockStyle,
                textDecoration = blockDecoration,
                textAlign = blockAlign,
                color = blockColor
            ),
            cursorBrush = SolidColor(DuoBlue),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .testTag("note_block_input_$index")
        )
    }
}

@Composable
fun RenderTableBlock(
    block: NoteBlock,
    onTableChange: (List<List<String>>) -> Unit,
    onClick: () -> Unit
) {
    val rows = block.tableRows

    // Local column sizes for robust scaling
    val columnsCount = if (rows.isNotEmpty()) rows[0].size else 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .border(BorderStroke(1.dp, themeBorderColor), RoundedCornerShape(8.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Vocabulary Table", color = DuoBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)

            // Dynamic Table Operations buttons row
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                // Add Row
                Icon(
                    Icons.Default.AddCircle,
                    contentDescription = "Add Row",
                    tint = DuoGreen,
                    modifier = Modifier
                        .size(24.dp)
                        .clickable {
                            val mutableRows = rows.map { it.toMutableList() }.toMutableList()
                            val newRow = List(columnsCount) { "" }
                            mutableRows.add(newRow.toMutableList())
                            onTableChange(mutableRows)
                        }
                        .testTag("table_add_row_btn")
                )
                Spacer(modifier = Modifier.width(4.dp))
                // Add Column
                Icon(
                    Icons.Default.ViewColumn,
                    contentDescription = "Add Column",
                    tint = DuoBlue,
                    modifier = Modifier
                        .size(24.dp)
                        .clickable {
                            val mutableRows = rows.map { it.toMutableList() }.toMutableList()
                            mutableRows.forEach { it.add("") }
                            onTableChange(mutableRows)
                        }
                        .testTag("table_add_col_btn")
                )
                Spacer(modifier = Modifier.width(4.dp))
                // Remove last row
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete Row",
                    tint = DuoRed,
                    modifier = Modifier
                        .size(24.dp)
                        .clickable {
                            if (rows.size > 1) {
                                val mutableRows = rows.map { it.toMutableList() }.toMutableList()
                                mutableRows.removeAt(mutableRows.size - 1)
                                onTableChange(mutableRows)
                            }
                        }
                        .testTag("table_delete_row_btn")
                )
            }
        }

        // Horizontal scroll because tables can grow wide
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            rows.forEachIndexed { rowIndex, row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    row.forEachIndexed { colIndex, cellValue ->
                        // Render cell OutlinedTextField or block basic entry
                        Box(
                            modifier = Modifier
                                .width(120.dp)
                                .background(
                                    color = if (rowIndex == 0) themeBorderColor else themeSurfaceColor,
                                    shape = RoundedCornerShape(4.dp)
                                )
                                .border(
                                    BorderStroke(
                                        1.dp,
                                        if (rowIndex == 0) DuoBlue else themeBorderColor
                                    ),
                                    shape = RoundedCornerShape(4.dp)
                                )
                                .padding(horizontal = 6.dp, vertical = 8.dp)
                        ) {
                            BasicTextField(
                                value = cellValue,
                                onValueChange = { newVal ->
                                    val mutableRows = rows.map { it.toMutableList() }.toMutableList()
                                    mutableRows[rowIndex][colIndex] = newVal
                                    onTableChange(mutableRows)
                                },
                                textStyle = TextStyle(
                                    fontSize = 13.sp,
                                    fontWeight = if (rowIndex == 0) FontWeight.Bold else FontWeight.Normal,
                                    color = if (rowIndex == 0) DuoBlue else themeTextColor
                                ),
                                cursorBrush = SolidColor(DuoBlue),
                                modifier = Modifier.fillMaxWidth()
                                    .testTag("table_cell_${rowIndex}_${colIndex}")
                            )
                        }
                    }
                }
            }
        }
    }
}
