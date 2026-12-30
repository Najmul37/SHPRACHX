package com.example.view

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.PrepositionEntity
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun PrepositionsScreen(
    viewModel: GermanLingoViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val allPrepositions by viewModel.allPrepositions.collectAsState()
    
    // UI state parameters
    var activeCategory by remember { mutableStateOf("A1") }
    val filteredPrepositions by remember {
        derivedStateOf {
            allPrepositions.filter { it.cefrLevel.equals(activeCategory, ignoreCase = true) }
        }
    }
    
    var activeCardIndex by remember(activeCategory) { mutableStateOf(0) }
    var isCardFlipped by remember { mutableStateOf(false) }
    
    // Dialog statuses
    var showAddDialog by remember { mutableStateOf(false) }
    var showImportJsonDialog by remember { mutableStateOf(false) }
    var showImportCsvDialog by remember { mutableStateOf(false) }
    var showPrepositionDetailsDialog by remember { mutableStateOf<PrepositionEntity?>(null) }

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
                    .border(
                        width = 1.dp,
                        color = themeBorderColor,
                        shape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
                    ),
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
                            text = "PREPOSITIONS",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .background(DuoBlue.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "CASES",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                color = DuoBlue
                            )
                        }
                    }
                    Text(
                        text = "Master Akkusativ, Dativ & Two-Way Wechselpräpositionen",
                        fontSize = 10.sp,
                        color = DuoGray
                    )
                }

                // Plus action button
                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(DuoGreen.copy(alpha = 0.15f))
                        .testTag("add_preposition_card_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add custom preposition",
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
                    val itemsInLevel = allPrepositions.count { it.cefrLevel.equals(category, ignoreCase = true) }
                    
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
                                activeCardIndex = 0
                            }
                            .testTag("preposition_level_chip_$category"),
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
                                text = "$itemsInLevel items",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isPicked) Color.White.copy(alpha = 0.8f) else DuoGray
                            )
                        }
                    }
                }
            }

            // 3. Central Compact Preposition Layout view 
            if (filteredPrepositions.isNotEmpty()) {
                val clampedIndex = activeCardIndex.coerceAtMost(filteredPrepositions.size - 1)
                val currentPreposition = filteredPrepositions[clampedIndex]

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    // Flipping animations
                    val rotationState by animateFloatAsState(
                        targetValue = if (isCardFlipped) 180f else 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "prepCardFlip"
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
                                color = if (isCardFlipped) DuoBlue else DuoOrange,
                                shape = RoundedCornerShape(24.dp)
                            )
                            .clickable { isCardFlipped = !isCardFlipped }
                            .testTag("preposition_flip_surface"),
                        colors = CardDefaults.cardColors(containerColor = themeSurfaceColor),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (rotationState <= 90f) {
                                // ----------------------------------------------------
                                // FRONT SIDE
                                // ----------------------------------------------------
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    // Badge header
                                    Box(
                                        modifier = Modifier
                                            .background(DuoOrange.copy(alpha = 0.15f), RoundedCornerShape(50))
                                            .border(1.dp, DuoOrange, RoundedCornerShape(50))
                                            .padding(horizontal = 12.dp, vertical = 3.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = currentPreposition.cefrLevel,
                                            color = DuoOrange,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp
                                        )
                                    }
                                    
                                    Spacer(modifier = Modifier.height(12.dp))
                                    
                                    // Target Preposition Word
                                    Text(
                                        text = currentPreposition.preposition,
                                        style = MaterialTheme.typography.headlineLarge.copy(
                                            fontWeight = FontWeight.Black,
                                            color = Color.White,
                                            fontSize = 28.sp
                                        ),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.testTag("preposition_front_word")
                                    )
                                    
                                    Spacer(modifier = Modifier.height(12.dp))
                                    
                                    // Pronounce Action Button
                                    IconButton(
                                        onClick = {
                                            viewModel.speakGerman(currentPreposition.preposition)
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .shadow(2.dp, CircleShape)
                                            .background(DuoOrange, CircleShape)
                                            .testTag("preposition_audio_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = "Speak Preposition",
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
                                // BACK SIDE (No mirrored glyph side)
                                // ----------------------------------------------------
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { rotationY = 180f },
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = currentPreposition.preposition,
                                            fontWeight = FontWeight.Black,
                                            color = DuoOrange,
                                            fontSize = 15.sp
                                        )
                                        
                                        IconButton(
                                            onClick = { viewModel.deletePreposition(currentPreposition) },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete card",
                                                tint = DuoGray,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    // Content formatted neatly:
                                    // 1. Required Case
                                    // 2. Meaning (EN/BN)
                                    // 3. Quick Chips to open details popup

                                    // 1. REQUIRED CASE (with custom compact visual indicators: Akk / Dat)
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = "REQUIRED CASE",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = DuoGray
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        
                                        val reqCase = currentPreposition.requiredCase
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (reqCase.contains("Akkusativ", ignoreCase = true)) {
                                                Box(
                                                    modifier = Modifier
                                                        .background(DuoRed.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                                        .border(1.dp, DuoRed, RoundedCornerShape(6.dp))
                                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Box(modifier = Modifier.size(6.dp).background(DuoRed, CircleShape))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Akkusativ", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = DuoRed)
                                                    }
                                                }
                                            }
                                            
                                            if (reqCase.contains("+") || (reqCase.contains("Akkusativ", ignoreCase = true) && reqCase.contains("Dativ", ignoreCase = true)) || reqCase.contains("Wechsel", ignoreCase = true)) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(text = "/", color = DuoGray, fontSize = 11.sp)
                                                Spacer(modifier = Modifier.width(6.dp))
                                            }
                                            
                                            if (reqCase.contains("Dativ", ignoreCase = true)) {
                                                Box(
                                                    modifier = Modifier
                                                        .background(DuoBlue.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                                        .border(1.dp, DuoBlue, RoundedCornerShape(6.dp))
                                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Box(modifier = Modifier.size(6.dp).background(DuoBlue, CircleShape))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Dativ", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = DuoBlue)
                                                    }
                                                }
                                            }
                                            
                                            if (!reqCase.contains("Akkusativ", ignoreCase = true) && !reqCase.contains("Dativ", ignoreCase = true)) {
                                                Box(
                                                    modifier = Modifier
                                                        .background(DuoGreen.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                                        .border(1.dp, DuoGreen, RoundedCornerShape(6.dp))
                                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                                ) {
                                                    Text(reqCase, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = DuoGreen)
                                                }
                                            }
                                        }
                                    }

                                    // 2. MEANING
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = "MEANING",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = DuoGray
                                        )
                                        Text(
                                            text = "EN: ${currentPreposition.englishMeaning}",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "BN: ${currentPreposition.banglaMeaning}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.LightGray
                                        )
                                    }

                                    // 3. Quick Chips to Open Details Dialog
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "QUICK STUDY ACTIONS",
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
                                                    showPrepositionDetailsDialog = currentPreposition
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
                                                    containerColor = DuoOrange.copy(alpha = 0.15f),
                                                    labelColor = DuoOrange,
                                                    leadingIconContentColor = DuoOrange
                                                ),
                                                border = AssistChipDefaults.assistChipBorder(borderColor = DuoOrange.copy(alpha = 0.3f), enabled = true),
                                                modifier = Modifier.weight(1f).testTag("preposition_details_chip")
                                            )
                                            
                                            // Grammar Chip
                                            AssistChip(
                                                onClick = {
                                                    showPrepositionDetailsDialog = currentPreposition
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
                                                modifier = Modifier.weight(1f).testTag("preposition_grammar_chip")
                                            )
                                            
                                            // Z.B. Chip
                                            AssistChip(
                                                onClick = {
                                                    showPrepositionDetailsDialog = currentPreposition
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
                                                modifier = Modifier.weight(1f).testTag("preposition_zb_chip")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Buttons list control UI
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
                                    contentDescription = "Previous slide",
                                    tint = if (activeCardIndex > 0) Color.White else DuoGray,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        // Counter indicators
                        Text(
                            text = "Item ${clampedIndex + 1} / ${filteredPrepositions.size}",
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
                                    if (clampedIndex < filteredPrepositions.size - 1) {
                                        activeCardIndex++
                                        isCardFlipped = false
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "Next slide",
                                    tint = if (clampedIndex < filteredPrepositions.size - 1) Color.White else DuoGray,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                // Empty view state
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
                            imageVector = Icons.Default.Language,
                            contentDescription = "Empty file icon",
                            tint = DuoOrange,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Text(
                        text = "No Prepositions inside $activeCategory",
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp,
                        color = Color.White
                    )
                    
                    Spacer(modifier = Modifier.height(6.dp))
                    
                    Text(
                        text = "Customize and build database cards easily using the importers and controllers below.",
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
    // SHEET DIALOGS
    // ------------------------------------------------------------------------

    // A. Dialog: INSERT MANUAL CARD
    if (showAddDialog) {
        var prepositionVal by remember { mutableStateOf("") }
        var levelVal by remember { mutableStateOf(activeCategory) }
        var caseVal by remember { mutableStateOf("Akkusativ") }
        var enMeaning by remember { mutableStateOf("") }
        var bnMeaning by remember { mutableStateOf("") }
        var ruleVal by remember { mutableStateOf("") }
        var exampleVal by remember { mutableStateOf("") }

        val levelOptions = listOf("A1", "A2", "B1", "B2", "C1")
        val caseOptions = listOf("Akkusativ", "Dativ", "Akkusativ + Dativ")

        AlertDialog(
            modifier = Modifier.dialogFadeScale(),
            onDismissRequest = { showAddDialog = false },
            title = {
                Text(
                    text = "Add Preposition Card",
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = Color.White
                )
            },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = prepositionVal,
                            onValueChange = { prepositionVal = it },
                            label = { Text("Preposition (e.g., mit)", color = DuoGray) },
                            textStyle = LocalTextStyle.current.copy(color = Color.White),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DuoOrange,
                                unfocusedBorderColor = themeBorderColor
                            ),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    item {
                        Column {
                            Text("CEFR Level:", fontSize = 11.sp, color = DuoGray, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                levelOptions.forEach { lvl ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(30.dp)
                                            .background(if (levelVal == lvl) DuoOrange else themeBgColor, RoundedCornerShape(6.dp))
                                            .border(1.dp, if (levelVal == lvl) DuoOrangeDark else themeBorderColor, RoundedCornerShape(6.dp))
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
                            Text("Required Case:", fontSize = 11.sp, color = DuoGray, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                caseOptions.forEach { cs ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(32.dp)
                                            .background(if (caseVal == cs) DuoBlue else themeBgColor, RoundedCornerShape(6.dp))
                                            .border(1.dp, if (caseVal == cs) DuoBlueDark else themeBorderColor, RoundedCornerShape(6.dp))
                                            .clickable { caseVal = cs },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = when (cs) {
                                                "Akkusativ" -> "🔴 Akk"
                                                "Dativ" -> "🔵 Dat"
                                                else -> "🔴 Akk / 🔵 Dat"
                                            },
                                            fontSize = 9.sp,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = enMeaning,
                            onValueChange = { enMeaning = it },
                            label = { Text("English Meaning (e.g. they)", color = DuoGray) },
                            textStyle = LocalTextStyle.current.copy(color = Color.White),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DuoOrange,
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
                                focusedBorderColor = DuoOrange,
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
                            label = { Text("Usage Rule description", color = DuoGray) },
                            textStyle = LocalTextStyle.current.copy(color = Color.White),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DuoOrange,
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
                                focusedBorderColor = DuoOrange,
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
                        if (prepositionVal.isEmpty() || enMeaning.isEmpty() || bnMeaning.isEmpty() || exampleVal.isEmpty()) {
                            Toast.makeText(context, "Please configure mandatory fields", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        viewModel.insertManualPreposition(
                            preposition = prepositionVal,
                            cefrLevel = levelVal,
                            requiredCase = caseVal,
                            englishMeaning = enMeaning,
                            banglaMeaning = bnMeaning,
                            usageRule = ruleVal,
                            exampleSentence = exampleVal
                        )
                        showAddDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DuoOrange)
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
    "preposition": "nach",
    "cefrLevel": "A1",
    "requiredCase": "Dativ",
    "englishMeaning": "to (cities/countries) / after",
    "banglaMeaning": "অভিমুখে / পর",
    "usageRule": "Always requires Dativ case",
    "exampleSentence": "Ich fliege nach Berlin."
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
                        val res = viewModel.importJsonPrepositions(jsonText)
                        if (res.isSuccess) {
                            Toast.makeText(context, "Successfully imported ${res.getOrNull()} preposition items!", Toast.LENGTH_LONG).show()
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
        val sampleCsv = "preposition,level,requiredCase,english,bangla,rule,example\n" +
                "nach,A1,Dativ,to,দিকে,Always requires Dativ,Ich fliege nach Berlin."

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
                        text = "Paste CSV syntax lines in the exact column order: preposition, level, requiredCase, english, bangla, rule, example",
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
                        placeholder = { Text("preposition,level,requiredCase,english,bangla,rule,example...", color = DuoGray, fontSize = 11.sp) },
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
                        val res = viewModel.importCsvPrepositions(csvText)
                        if (res.isSuccess) {
                            Toast.makeText(context, "Successfully imported ${res.getOrNull()} preposition items!", Toast.LENGTH_LONG).show()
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

    if (showPrepositionDetailsDialog != null) {
        PrepositionDetailsModal(
            preposition = showPrepositionDetailsDialog!!,
            onDismiss = { showPrepositionDetailsDialog = null },
            viewModel = viewModel
        )
    }
}

@Composable
fun PrepositionDetailsModal(
    preposition: PrepositionEntity,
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
                        .background(DuoOrange.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "PREPOSITION",
                        color = DuoOrange,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = preposition.preposition,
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
                // I. Case & Overview Section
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
                            text = "REQUIRED GRAMMATICAL CASE",
                            color = DuoGray,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            letterSpacing = 0.5.sp
                        )
                        
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(DuoGreen.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "CEFR ${preposition.cefrLevel}",
                                    color = DuoGreen,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            
                            val reqCase = preposition.requiredCase
                            if (reqCase.contains("Akkusativ", ignoreCase = true)) {
                                Box(
                                    modifier = Modifier
                                        .background(DuoRed.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                        .border(1.dp, DuoRed, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("🔴 Akkusativ", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = DuoRed)
                                }
                            }
                            if (reqCase.contains("Dativ", ignoreCase = true)) {
                                Box(
                                    modifier = Modifier
                                        .background(DuoBlue.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                        .border(1.dp, DuoBlue, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("🔵 Dativ", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = DuoBlue)
                                }
                            }
                            if (!reqCase.contains("Akkusativ", ignoreCase = true) && !reqCase.contains("Dativ", ignoreCase = true)) {
                                Box(
                                    modifier = Modifier
                                        .background(DuoBlue.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                        .border(1.dp, DuoBlue, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(reqCase, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = DuoBlue)
                                }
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
                                text = preposition.englishMeaning,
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
                                text = preposition.banglaMeaning,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.LightGray
                            )
                        }
                    }
                }

                // II. Usage Rule section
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
                            text = "USAGE RULES & EXPLANATIONS",
                            color = DuoGray,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            letterSpacing = 0.5.sp
                        )
                        Divider(color = themeBorderColor, thickness = 1.dp)
                        Text(
                            text = preposition.usageRule.ifEmpty { "Used as standard German preposition governing grammatical case changes for corresponding nouns and articles." },
                            fontSize = 14.sp,
                            color = Color.White,
                            lineHeight = 18.sp
                        )
                        
                        Spacer(modifier = Modifier.height(4.dp))
                        
                        val caseLower = preposition.requiredCase.lowercase()
                        val extraCaseNotice = when {
                            caseLower.contains("wechsel") || caseLower.contains("+") || (caseLower.contains("akkusativ") && caseLower.contains("dativ")) -> {
                                "💡 Two-Way (Wechselpräpositionen) rule applies: Use Akkusativ if there is movement/action from point A to B (Wohin? - Where to?). Use Dativ for static location or movement strictly within one location (Wo? - Where at?)"
                            }
                            caseLower.contains("akkusativ") -> {
                                "🔴 Akkusativ rule: Noun articles must change to accusative case. Masculine: der -> den, ein -> einen. Feminine/Neuter/Plural stay as standard."
                            }
                            caseLower.contains("dativ") -> {
                                "🔵 Dativ rule: Noun articles must change to dative case. Masculine/Neuter: der/das -> dem, ein -> einem. Feminine: die -> der, eine -> einer. Plural: die -> den + -n suffix added to the noun!"
                            }
                            else -> "💡 Practice nouns following this preposition according to German grammatical declensions."
                        }
                        
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(DuoBlue.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = extraCaseNotice,
                                fontSize = 11.sp,
                                color = DuoBlue,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }

                // III. Example Sentence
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
                                onClick = { viewModel.speakGerman(preposition.exampleSentence) },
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
                                text = preposition.exampleSentence,
                                fontSize = 15.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = DuoOrange)
            ) {
                Text("GOT IT", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        containerColor = themeSurfaceColor,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.dialogFadeScale().border(2.dp, DuoOrange, RoundedCornerShape(24.dp)).testTag("preposition_details_dialog")
    )
}
