package com.example.view

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.ConnectorEntity
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun ConnectorsScreen(
    viewModel: GermanLingoViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val allConnectors by viewModel.allConnectors.collectAsState()
    
    // UI state parameters
    var activeCategory by remember { mutableStateOf("A1") }
    val filteredConnectors by remember {
        derivedStateOf {
            allConnectors.filter { it.cefrLevel.equals(activeCategory, ignoreCase = true) }
        }
    }
    
    var activeCardIndex by remember(activeCategory) { mutableStateOf(0) }
    var isCardFlipped by remember { mutableStateOf(false) }
    
    // Populating import modal statuses
    var showAddDialog by remember { mutableStateOf(false) }
    var showImportJsonDialog by remember { mutableStateOf(false) }
    var showImportCsvDialog by remember { mutableStateOf(false) }
    var showConnectorDetailsDialog by remember { mutableStateOf<ConnectorEntity?>(null) }

    // Floating action button toggle to open manual additions
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. Premium Minimalist Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(themeSurfaceColor)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .border(width = 1.dp, color = themeBorderColor, shape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { viewModel.setScreen("home") },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(themeBgColor)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to home screen",
                        tint = DuoGreenDark,
                        modifier = Modifier.size(20.dp)
                    )
                }
                
                Spacer(modifier = Modifier.width(10.dp))
                
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "CONNECTORS",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .background(DuoGreen.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "Beta",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = DuoGreen
                            )
                        }
                    }
                    Text(
                        text = "Master German sentence order & clauses seamlessly",
                        fontSize = 10.sp,
                        color = DuoGray
                    )
                }

                // Add button for importers
                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(DuoGreen.copy(alpha = 0.15f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add custom connectors",
                        tint = DuoGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // 2. CEFR level selection tabs
            val levelCategories = listOf("A1", "A2", "B1", "B2", "C1")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                levelCategories.forEach { category ->
                    val isPicked = activeCategory == category
                    val itemsInLevel = allConnectors.count { it.cefrLevel.equals(category, ignoreCase = true) }
                    
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isPicked) DuoGreen else themeSurfaceColor)
                            .border(
                                width = 1.5.dp,
                                color = if (isPicked) DuoGreenDark else themeBorderColor,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                activeCategory = category
                                isCardFlipped = false
                            }
                            .testTag("connector_level_chip_$category"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = category,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (isPicked) Color.White else Color.LightGray
                            )
                            Text(
                                text = "$itemsInLevel cards",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isPicked) Color.White.copy(alpha = 0.8f) else DuoGray
                            )
                        }
                    }
                }
            }

            // 3. Central Compact Learning Panel
            if (filteredConnectors.isNotEmpty()) {
                val clampedIndex = activeCardIndex.coerceAtMost(filteredConnectors.size - 1)
                val currentConnector = filteredConnectors[clampedIndex]

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    // Card flip animator wrapper
                    val rotationState by animateFloatAsState(
                        targetValue = if (isCardFlipped) 180f else 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "cardFlipRotation"
                    )

                    Card(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .height(250.dp)
                            .graphicsLayer {
                                rotationY = rotationState
                                cameraDistance = 12 * density
                            }
                            .shadow(8.dp, RoundedCornerShape(24.dp))
                            .background(themeSurfaceColor, RoundedCornerShape(24.dp))
                            .border(
                                width = 3.dp,
                                color = if (isCardFlipped) DuoBlue else DuoGreen,
                                shape = RoundedCornerShape(24.dp)
                            )
                            .clickable { isCardFlipped = !isCardFlipped }
                            .testTag("connector_flip_surface"),
                        colors = CardDefaults.cardColors(containerColor = themeSurfaceColor),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            // Rotation checks to avoid visual mirror inversion of fonts
                            if (rotationState <= 90f) {
                                // ----------------------------------------------------
                                // FRONT SIDE
                                // ----------------------------------------------------
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    // CEFR badge pill
                                    Box(
                                        modifier = Modifier
                                            .background(DuoGreen.copy(alpha = 0.15f), RoundedCornerShape(50))
                                            .border(1.dp, DuoGreen, RoundedCornerShape(50))
                                            .padding(horizontal = 12.dp, vertical = 3.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = currentConnector.cefrLevel,
                                            color = DuoGreen,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp
                                        )
                                    }
                                    
                                    Spacer(modifier = Modifier.height(12.dp))
                                    
                                    // Target Connector word
                                    Text(
                                        text = currentConnector.connector,
                                        style = MaterialTheme.typography.headlineLarge.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            fontSize = 28.sp
                                        ),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.testTag("connector_front_word")
                                    )
                                    
                                    Spacer(modifier = Modifier.height(12.dp))
                                    
                                    // Speak German Button
                                    IconButton(
                                        onClick = {
                                            viewModel.speakGerman(currentConnector.connector)
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .shadow(2.dp, CircleShape)
                                            .background(DuoGreen, CircleShape)
                                            .testTag("connector_audio_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = "Speak German word",
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    
                                    Spacer(modifier = Modifier.height(6.dp))
                                    
                                    Text(
                                        text = "Tap Card to Flip",
                                        fontSize = 10.sp,
                                        color = DuoGray,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            } else {
                                // ----------------------------------------------------
                                // BACK SIDE (Mirroglyph corrected layer)
                                // ----------------------------------------------------
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { rotationY = 180f },
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    // Level Badge info
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = currentConnector.connector,
                                            fontWeight = FontWeight.Black,
                                            color = DuoBlue,
                                            fontSize = 15.sp
                                        )
                                        
                                        // Level chip
                                        Box(
                                            modifier = Modifier
                                                .background(DuoBlue.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = currentConnector.cefrLevel,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                color = DuoBlue
                                            )
                                        }
                                    }

                                    // 1. MEANING (EN/BN)
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = "MEANING",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = DuoGray
                                        )
                                        Text(
                                            text = "EN: ${currentConnector.englishMeaning}",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "BN: ${currentConnector.banglaMeaning}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.LightGray
                                        )
                                    }

                                    // 2. CONNECTOR TYPE
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "CONNECTOR TYPE",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = DuoGray
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Box(
                                                modifier = Modifier
                                                    .background(DuoOrange.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = currentConnector.connectorType,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = DuoOrange
                                                )
                                            }
                                        }
                                    }

                                    // 3. Quick Chips to Open Details Overview Dialog
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "QUICK OVERVIEWS",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black,
                                            color = DuoGray
                                        )
                                        
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            // Details Chip
                                            AssistChip(
                                                onClick = {
                                                    showConnectorDetailsDialog = currentConnector
                                                },
                                                label = { Text("Details", fontWeight = FontWeight.Bold, fontSize = 10.sp) },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Info,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                },
                                                colors = AssistChipDefaults.assistChipColors(
                                                    containerColor = DuoBlue.copy(alpha = 0.15f),
                                                    labelColor = DuoBlue,
                                                    leadingIconContentColor = DuoBlue
                                                ),
                                                border = AssistChipDefaults.assistChipBorder(borderColor = DuoBlue.copy(alpha = 0.3f), enabled = true),
                                                modifier = Modifier.weight(1f).testTag("connector_details_chip")
                                            )
                                            
                                            // Grammar Chip
                                            AssistChip(
                                                onClick = {
                                                    showConnectorDetailsDialog = currentConnector
                                                },
                                                label = { Text("Grammar", fontWeight = FontWeight.Bold, fontSize = 10.sp) },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Book,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                },
                                                colors = AssistChipDefaults.assistChipColors(
                                                    containerColor = DuoGreen.copy(alpha = 0.15f),
                                                    labelColor = DuoGreen,
                                                    leadingIconContentColor = DuoGreen
                                                ),
                                                border = AssistChipDefaults.assistChipBorder(borderColor = DuoGreen.copy(alpha = 0.3f), enabled = true),
                                                modifier = Modifier.weight(1f).testTag("connector_grammar_chip")
                                            )
                                            
                                            // Z.B. Chip
                                            AssistChip(
                                                onClick = {
                                                    showConnectorDetailsDialog = currentConnector
                                                },
                                                label = { Text("Z.B.", fontWeight = FontWeight.Bold, fontSize = 10.sp) },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Lightbulb,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                },
                                                colors = AssistChipDefaults.assistChipColors(
                                                    containerColor = DuoOrange.copy(alpha = 0.15f),
                                                    labelColor = DuoOrange,
                                                    leadingIconContentColor = DuoOrange
                                                ),
                                                border = AssistChipDefaults.assistChipBorder(borderColor = DuoOrange.copy(alpha = 0.3f), enabled = true),
                                                modifier = Modifier.weight(1f).testTag("connector_zb_chip")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Carousel Control buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(0.92f),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = themeSurfaceColor,
                            modifier = Modifier
                                .size(40.dp)
                                .border(1.dp, themeBorderColor, CircleShape)
                                .clickable {
                                    if (activeCardIndex > 0) {
                                        activeCardIndex--
                                        isCardFlipped = false
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.ChevronLeft,
                                    contentDescription = "Previous card",
                                    tint = if (activeCardIndex > 0) Color.White else DuoGray,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        // Progress numbers
                        Text(
                            text = "Card ${clampedIndex + 1} / ${filteredConnectors.size}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Surface(
                            shape = CircleShape,
                            color = themeSurfaceColor,
                            modifier = Modifier
                                .size(40.dp)
                                .border(1.dp, themeBorderColor, CircleShape)
                                .clickable {
                                    if (clampedIndex < filteredConnectors.size - 1) {
                                        activeCardIndex++
                                        isCardFlipped = false
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "Next card",
                                    tint = if (clampedIndex < filteredConnectors.size - 1) Color.White else DuoGray,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                // Empty level state
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .background(themeSurfaceColor, CircleShape)
                            .border(1.dp, themeBorderColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = "Folder is empty",
                            tint = DuoOrange,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Text(
                        text = "No Connectors in Category $activeCategory",
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp,
                        color = Color.White
                    )
                    
                    Spacer(modifier = Modifier.height(6.dp))
                    
                    Text(
                        text = "Add custom connectors or populate default structures with the creator buttons below.",
                        fontSize = 12.sp,
                        color = DuoGray,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
            }

            // Footer removed for cleaner, more focused layout
        }
    }

    // ------------------------------------------------------------------------
    // DIALOGS & SHEET MODALS
    // ------------------------------------------------------------------------

    // A. Dialog: CREATE MANUAL CARD
    if (showAddDialog) {
        var connectorVal by remember { mutableStateOf("") }
        var levelVal by remember { mutableStateOf(activeCategory) }
        var typeVal by remember { mutableStateOf("Hauptsatz") }
        var enMeaning by remember { mutableStateOf("") }
        var bnMeaning by remember { mutableStateOf("") }
        var ruleVal by remember { mutableStateOf("") }
        var exampleVal by remember { mutableStateOf("") }

        val typeOptions = listOf("Hauptsatz", "Nebensatz", "Konjunktion", "Adverb")
        val levelOptions = listOf("A1", "A2", "B1", "B2", "C1")

        AlertDialog(
            modifier = Modifier.dialogFadeScale(),
            onDismissRequest = { showAddDialog = false },
            title = {
                Text(
                    text = "Add Connector Card",
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = Color.White
                )
            },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = connectorVal,
                            onValueChange = { connectorVal = it },
                            label = { Text("Connector (e.g. weil)", color = DuoGray) },
                            textStyle = LocalTextStyle.current.copy(color = Color.White),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DuoGreen,
                                unfocusedBorderColor = themeBorderColor
                            ),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    item {
                        Column {
                            Text("CEFR Level:", fontSize = 11.sp, color = DuoGray, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                levelOptions.forEach { lvl ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(30.dp)
                                            .background(if (levelVal == lvl) DuoGreen else themeBgColor, RoundedCornerShape(6.dp))
                                            .border(1.dp, if (levelVal == lvl) DuoGreenDark else themeBorderColor, RoundedCornerShape(6.dp))
                                            .clickable { levelVal = lvl },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(text = lvl, fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Column {
                            Text("Connector Type:", fontSize = 11.sp, color = DuoGray, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                typeOptions.forEach { typ ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(30.dp)
                                            .background(if (typeVal == typ) DuoOrange else themeBgColor, RoundedCornerShape(6.dp))
                                            .border(1.dp, if (typeVal == typ) DuoOrangeDark else themeBorderColor, RoundedCornerShape(6.dp))
                                            .clickable { typeVal = typ },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(text = typ, fontSize = 9.sp, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = enMeaning,
                            onValueChange = { enMeaning = it },
                            label = { Text("English Meaning", color = DuoGray) },
                            textStyle = LocalTextStyle.current.copy(color = Color.White),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DuoGreen,
                                unfocusedBorderColor = themeBorderColor
                            ),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    item {
                        OutlinedTextField(
                            value = bnMeaning,
                            onValueChange = { bnMeaning = it },
                            label = { Text("Bangla Meaning", color = DuoGray) },
                            textStyle = LocalTextStyle.current.copy(color = Color.White),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DuoGreen,
                                unfocusedBorderColor = themeBorderColor
                            ),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    item {
                        OutlinedTextField(
                            value = ruleVal,
                            onValueChange = { ruleVal = it },
                            label = { Text("Grammar Rule notes (e.g. Verb at end)", color = DuoGray) },
                            textStyle = LocalTextStyle.current.copy(color = Color.White),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DuoGreen,
                                unfocusedBorderColor = themeBorderColor
                            ),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    item {
                        OutlinedTextField(
                            value = exampleVal,
                            onValueChange = { exampleVal = it },
                            label = { Text("Example Sentence (ONE ONLY)", color = DuoGray) },
                            textStyle = LocalTextStyle.current.copy(color = Color.White),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DuoGreen,
                                unfocusedBorderColor = themeBorderColor
                            ),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (connectorVal.isEmpty() || enMeaning.isEmpty() || bnMeaning.isEmpty() || ruleVal.isEmpty() || exampleVal.isEmpty()) {
                            Toast.makeText(context, "Please configure all fields", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        viewModel.insertManualConnector(
                            connector = connectorVal,
                            cefrLevel = levelVal,
                            englishMeaning = enMeaning,
                            banglaMeaning = bnMeaning,
                            connectorType = typeVal,
                            grammarRule = ruleVal,
                            exampleSentence = exampleVal
                        )
                        showAddDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DuoGreen)
                ) {
                    Text("Add Card", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancel", color = DuoGray)
                }
            },
            containerColor = themeSurfaceColor,
            shape = RoundedCornerShape(24.dp)
        )
    }

    // B. Dialog: IMPORT JSON CONTROLLERS
    if (showImportJsonDialog) {
        var jsonText by remember { mutableStateOf("") }
        val sampleJson = """[
  {
    "connector": "da",
    "cefrLevel": "B1",
    "englishMeaning": "since / as",
    "banglaMeaning": "যেহেতু",
    "connectorType": "Nebensatz",
    "grammarRule": "Verb goes to the very end",
    "exampleSentence": "Ich bleibe im Bett, da ich krank bin."
  }
]"""

        AlertDialog(
            modifier = Modifier.dialogFadeScale(),
            onDismissRequest = { showImportJsonDialog = false },
            title = {
                Text(
                    text = "Import JSON Array",
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = Color.White
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Paste a valid JSON array matching standard templates:",
                        fontSize = 11.sp,
                        color = DuoGray
                    )
                    
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(themeBgColor, RoundedCornerShape(8.dp))
                            .border(1.dp, themeBorderColor, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        Text(
                            text = sampleJson,
                            fontSize = 8.sp,
                            fontFamily = FontFamily.Monospace,
                            color = DuoBlue,
                            maxLines = 8
                        )
                    }
                    
                    OutlinedTextField(
                        value = jsonText,
                        onValueChange = { jsonText = it },
                        placeholder = { Text("Paste JSON array string here...", color = DuoGray, fontSize = 11.sp) },
                        textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DuoBlue,
                            unfocusedBorderColor = themeBorderColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (jsonText.isEmpty()) return@Button
                        val res = viewModel.importJsonConnectors(jsonText)
                        if (res.isSuccess) {
                            Toast.makeText(context, "Successfully imported ${res.getOrNull()} cards!", Toast.LENGTH_LONG).show()
                            showImportJsonDialog = false
                        } else {
                            Toast.makeText(context, "Import failed: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DuoBlue)
                ) {
                    Text("Import Now", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportJsonDialog = false }) {
                    Text("Cancel", color = DuoGray)
                }
            },
            containerColor = themeSurfaceColor,
            shape = RoundedCornerShape(24.dp)
        )
    }

    // C. Dialog: IMPORT CSV CONTROLLERS
    if (showImportCsvDialog) {
        var csvText by remember { mutableStateOf("") }
        val sampleCsv = "connector,level,english,bangla,type,rule,example\n" +
                "da,B1,since,যেহেতু,Nebensatz,Verb at end,Da ich müde bin..."

        AlertDialog(
            modifier = Modifier.dialogFadeScale(),
            onDismissRequest = { showImportCsvDialog = false },
            title = {
                Text(
                    text = "Import CSV Lines",
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = Color.White
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Paste CSV syntax lines in the exact column order: connector, level, english, bangla, type, rule, example",
                        fontSize = 11.sp,
                        color = DuoGray
                    )
                    
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(themeBgColor, RoundedCornerShape(8.dp))
                            .border(1.dp, themeBorderColor, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        Text(
                            text = sampleCsv,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            color = DuoOrange,
                            maxLines = 4
                        )
                    }
                    
                    OutlinedTextField(
                        value = csvText,
                        onValueChange = { csvText = it },
                        placeholder = { Text("Paste CSV lines here...", color = DuoGray, fontSize = 11.sp) },
                        textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DuoOrange,
                            unfocusedBorderColor = themeBorderColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (csvText.isEmpty()) return@Button
                        val res = viewModel.importCsvConnectors(csvText)
                        if (res.isSuccess) {
                            Toast.makeText(context, "Successfully imported ${res.getOrNull()} cards!", Toast.LENGTH_LONG).show()
                            showImportCsvDialog = false
                        } else {
                            Toast.makeText(context, "Import failed: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DuoOrange)
                ) {
                    Text("Import Now", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportCsvDialog = false }) {
                    Text("Cancel", color = DuoGray)
                }
            },
            containerColor = themeSurfaceColor,
            shape = RoundedCornerShape(24.dp)
        )
    }

    if (showConnectorDetailsDialog != null) {
        ConnectorDetailsModal(
            connector = showConnectorDetailsDialog!!,
            onDismiss = { showConnectorDetailsDialog = null },
            viewModel = viewModel
        )
    }
}

@Composable
fun ConnectorDetailsModal(
    connector: ConnectorEntity,
    onDismiss: () -> Unit,
    viewModel: GermanLingoViewModel
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .background(DuoBlue.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "CONNECTOR",
                        color = DuoBlue,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = connector.connector,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                    color = Color.White
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // I. Overview section
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(themeBgColor, RoundedCornerShape(14.dp))
                            .border(1.dp, themeBorderColor, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "OVERVIEW & TRANSIENT MEANINGS",
                            color = DuoGray,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            letterSpacing = 0.5.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .background(DuoGreen.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "CEFR ${connector.cefrLevel}",
                                    color = DuoGreen,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .background(DuoOrange.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = connector.connectorType,
                                    color = DuoOrange,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        
                        Divider(color = themeBorderColor, thickness = 1.dp)
                        
                        Column {
                            Text(
                                text = "English Translation",
                                fontSize = 11.sp,
                                color = DuoGray,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = connector.englishMeaning,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                        
                        Column {
                            Text(
                                text = "Bangla Translation",
                                fontSize = 11.sp,
                                color = DuoGray,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = connector.banglaMeaning,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.LightGray
                            )
                        }
                    }
                }

                // II. Grammar Rule section
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(themeBgColor, RoundedCornerShape(14.dp))
                            .border(1.dp, themeBorderColor, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "GRAMMAR RULES & BEHAVIOR",
                            color = DuoGray,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            letterSpacing = 0.5.sp
                        )
                        Divider(color = themeBorderColor, thickness = 1.dp)
                        Text(
                            text = connector.grammarRule,
                            fontSize = 14.sp,
                            color = Color.White,
                            lineHeight = 18.sp
                        )
                        
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(DuoBlue.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = when(connector.connectorType.lowercase()) {
                                    "hauptsatz" -> "💡 Hauptsatz word order: This connector occupies position 0 or position 1, or joins two main clauses without affecting normal word order (Subject + Verb + Object)."
                                    "nebensatz" -> "⚠️ Nebensatz word order: This subordinating connector forces the conjugated verb to move to the very end of the sub-clause!"
                                    "konjunktion" -> "💡 Coordinating conjunction: Connecting sentences in ADUSO rule style (aber, denn, und, sondern, oder) - occupies position 0, Verb stays in position 2."
                                    else -> "💡 Word order note: Be careful with the structural verb position (verb second vs verb final word order) for this clause category."
                                },
                                fontSize = 11.sp,
                                color = DuoBlue,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }

                // III. Usage & Example (Z.B.) section
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(themeBgColor, RoundedCornerShape(14.dp))
                            .border(1.dp, themeBorderColor, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PRACTICAL EXAMPLE (Z.B.)",
                                color = DuoGray,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                letterSpacing = 0.5.sp
                            )
                            IconButton(
                                onClick = { viewModel.speakGerman(connector.exampleSentence) },
                                modifier = Modifier
                                    .size(30.dp)
                                    .background(DuoOrange, CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Speak example sentence",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        
                        Divider(color = themeBorderColor, thickness = 1.dp)
                        
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(DuoOrange.copy(alpha = 0.05f), RoundedCornerShape(10.dp))
                                .border(1.dp, DuoOrange.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = connector.exampleSentence,
                                fontSize = 15.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 18.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        
                        Text(
                            text = "💡 Practice reading this sentence aloud. Click the speaker icon to hear the pronunciation.",
                            fontSize = 11.sp,
                            color = DuoGray,
                            lineHeight = 14.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = DuoBlue)
            ) {
                Text("GOT IT", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        containerColor = themeSurfaceColor,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.dialogFadeScale().border(2.dp, DuoBlue, RoundedCornerShape(24.dp)).testTag("connector_details_dialog")
    )
}

// Extension to cleanly bypass Modifier errors in standard code configurations
fun Modifier.fillModifier(): Modifier = this.fillMaxWidth()
