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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.SentencePatternEntity
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel

@Composable
fun SentencePatternsScreen(
    viewModel: GermanLingoViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val allSentencePatterns by viewModel.allSentencePatterns.collectAsState()
    
    // UI state parameters
    var activeCategory by remember { mutableStateOf("A1") }
    val filteredPatterns by remember {
        derivedStateOf {
            allSentencePatterns.filter { it.cefrLevel.equals(activeCategory, ignoreCase = true) }
        }
    }
    
    var activeCardIndex by remember(activeCategory) { mutableStateOf(0) }
    var isCardFlipped by remember { mutableStateOf(false) }
    
    // Dialog statuses
    var showAddDialog by remember { mutableStateOf(false) }
    var showImportJsonDialog by remember { mutableStateOf(false) }
    var showImportCsvDialog by remember { mutableStateOf(false) }
    var showPatternDetailsDialog by remember { mutableStateOf<SentencePatternEntity?>(null) }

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
                            text = "SENTENCE PATTERNS",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .background(DuoOrange.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "PATTERNS",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                color = DuoOrange
                            )
                        }
                    }
                    Text(
                        text = "Build natural sentences & master structural fluency",
                        fontSize = 10.sp,
                        color = DuoGray
                    )
                }

                // Add button header action
                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(DuoGreen.copy(alpha = 0.15f))
                        .testTag("add_sentence_pattern_card_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add custom sentence pattern",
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
                    val itemsInLevel = allSentencePatterns.count { it.cefrLevel.equals(category, ignoreCase = true) }
                    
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
                            .testTag("sentence_pattern_level_chip_$category"),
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

            // 3. Central Interactive Flashcard layout
            if (filteredPatterns.isNotEmpty()) {
                val clampedIndex = activeCardIndex.coerceAtMost(filteredPatterns.size - 1)
                val currentPattern = filteredPatterns[clampedIndex]

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val rotationState by animateFloatAsState(
                        targetValue = if (isCardFlipped) 180f else 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "patternCardFlip"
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
                            .testTag("sentence_pattern_flip_surface"),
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
                                // FRONT SIDE: Pattern, CEFR badge, audio button ONLY
                                // ----------------------------------------------------
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    // Header CEFR levels Badge
                                    Box(
                                        modifier = Modifier
                                            .background(DuoOrange.copy(alpha = 0.15f), RoundedCornerShape(50))
                                            .border(1.dp, DuoOrange, RoundedCornerShape(50))
                                            .padding(horizontal = 12.dp, vertical = 3.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = currentPattern.cefrLevel,
                                            color = DuoOrange,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp
                                        )
                                    }
                                    
                                    Spacer(modifier = Modifier.height(12.dp))
                                    
                                    // Target Pattern Text
                                    Text(
                                        text = currentPattern.pattern,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontWeight = FontWeight.Black,
                                            color = Color.White,
                                            fontSize = 24.sp
                                        ),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.testTag("sentence_pattern_front_word")
                                    )
                                    
                                    Spacer(modifier = Modifier.height(12.dp))
                                    
                                    // Pronunciation triggers
                                    IconButton(
                                        onClick = {
                                            viewModel.speakGerman(currentPattern.pattern)
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .shadow(2.dp, CircleShape)
                                            .background(DuoOrange, CircleShape)
                                            .testTag("sentence_pattern_audio_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = "Speak Pattern",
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
                                // BACK SIDE: Meaning, Structure Rule, ONE Example Sentence (Z.B.)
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
                                            text = currentPattern.pattern,
                                            fontWeight = FontWeight.Black,
                                            color = DuoOrange,
                                            fontSize = 15.sp
                                        )
                                        
                                        IconButton(
                                            onClick = { viewModel.deleteSentencePattern(currentPattern) },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete pattern card",
                                                tint = DuoGray,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    // 1. MEANING (EN / BN)
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = "MEANING",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = DuoGray
                                        )
                                        Text(
                                            text = "EN: ${currentPattern.englishMeaning}",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "BN: ${currentPattern.banglaMeaning}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.LightGray
                                        )
                                    }

                                    // 2. CLAUSE TYPE Badge row
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "CLAUSE STRUCTURE TYPE",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = DuoGray
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Box(
                                                modifier = Modifier
                                                    .background(DuoBlue.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = currentPattern.clauseType.ifEmpty { "Satz" },
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = DuoBlue
                                                )
                                            }
                                        }
                                    }

                                    // 3. Quick Study Action Chips to Open Details Overview Dialog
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
                                                    showPatternDetailsDialog = currentPattern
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
                                                modifier = Modifier.weight(1f).testTag("pattern_details_chip")
                                            )
                                            
                                            // Grammar Chip
                                            AssistChip(
                                                onClick = {
                                                    showPatternDetailsDialog = currentPattern
                                                },
                                                label = { Text("Structure", fontWeight = FontWeight.Bold, fontSize = 10.sp) },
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
                                                modifier = Modifier.weight(1f).testTag("pattern_grammar_chip")
                                            )
                                            
                                            // Z.B. Chip
                                            AssistChip(
                                                onClick = {
                                                    showPatternDetailsDialog = currentPattern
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
                                                modifier = Modifier.weight(1f).testTag("pattern_zb_chip")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Flashcard Carousel Controllers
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
                                    contentDescription = "Previous pattern slide",
                                    tint = if (activeCardIndex > 0) Color.White else DuoGray,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        // Counter indices
                        Text(
                            text = "Item ${clampedIndex + 1} / ${filteredPatterns.size}",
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
                                    if (clampedIndex < filteredPatterns.size - 1) {
                                        activeCardIndex++
                                        isCardFlipped = false
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "Next pattern slide",
                                    tint = if (clampedIndex < filteredPatterns.size - 1) Color.White else DuoGray,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                // Empty views state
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
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Empty tuning panel icon",
                            tint = DuoOrange,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Text(
                        text = "No Patterns Inside Level $activeCategory",
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp,
                        color = Color.White
                    )
                    
                    Spacer(modifier = Modifier.height(6.dp))
                    
                    Text(
                        text = "Customize and populate patterns securely utilizing the JSON and CSV importers configured below.",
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
    // SHEET ALERT DIALOGS
    // ------------------------------------------------------------------------

    // A. Dialog: INSERT MANUAL CARD
    if (showAddDialog) {
        var patternVal by remember { mutableStateOf("") }
        var levelVal by remember { mutableStateOf(activeCategory) }
        var enMeaning by remember { mutableStateOf("") }
        var bnMeaning by remember { mutableStateOf("") }
        var ruleVal by remember { mutableStateOf("") }
        var exampleVal by remember { mutableStateOf("") }
        var clauseVal by remember { mutableStateOf("Nebensatz") }

        val levelOptions = listOf("A1", "A2", "B1", "B2", "C1")
        val clauseOptions = listOf("Nebensatz", "Hauptsatz", "Fragesatz", "Infinitivsatz")

        AlertDialog(
            modifier = Modifier.dialogFadeScale(),
            onDismissRequest = { showAddDialog = false },
            title = {
                Text(
                    text = "Add Custom Sentence Pattern",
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
                            value = patternVal,
                            onValueChange = { patternVal = it },
                            label = { Text("Sentence Pattern (e.g., Es ist wichtig, dass...)", color = DuoGray) },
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
                            Text("Clause Type (for future AI categorizers):", fontSize = 11.sp, color = DuoGray, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                clauseOptions.forEach { cls ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(30.dp)
                                            .background(if (clauseVal == cls) DuoBlue else themeBgColor, RoundedCornerShape(6.dp))
                                            .border(1.dp, if (clauseVal == cls) DuoBlueDark else themeBorderColor, RoundedCornerShape(6.dp))
                                            .clickable { clauseVal = cls },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(text = cls.substring(0, 5) + ".", fontSize = 8.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = enMeaning,
                            onValueChange = { enMeaning = it },
                            label = { Text("English Meaning (e.g. It is crucial that...)", color = DuoGray) },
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
                            label = { Text("Structure Rule description", color = DuoGray) },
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
                        if (patternVal.isEmpty() || enMeaning.isEmpty() || bnMeaning.isEmpty() || exampleVal.isEmpty()) {
                            Toast.makeText(context, "Please fill in all mandatory fields", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        viewModel.insertManualSentencePattern(
                            pattern = patternVal,
                            cefrLevel = levelVal,
                            englishMeaning = enMeaning,
                            banglaMeaning = bnMeaning,
                            structureRule = ruleVal,
                            exampleSentence = exampleVal,
                            clauseType = clauseVal
                        )
                        showAddDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DuoOrange)
                ) {
                    Text("Add Pattern", color = Color.White)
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

    // B. Dialog: IMPORT JSON ARRAY CONFIGURATORS
    if (showImportJsonDialog) {
        var jsonText by remember { mutableStateOf("") }
        val sampleJson = """[
  {
    "pattern": "Ich möchte ...",
    "cefrLevel": "A1",
    "englishMeaning": "I would like to...",
    "banglaMeaning": "আমি ... চাই",
    "structureRule": "Needs conjugated möchte at index 2, secondary verb at end.",
    "exampleSentence": "Ich möchte Deutsch lernen."
  }
]"""

        AlertDialog(
            modifier = Modifier.dialogFadeScale(),
            onDismissRequest = { showImportJsonDialog = false },
            title = {
                Text(
                    text = "Import JSON Array Patterns",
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
                        text = "Paste a valid JSON array conforming to standard key schemas:",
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
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            color = Color.LightGray
                        )
                    }

                    OutlinedTextField(
                        value = jsonText,
                        onValueChange = { jsonText = it },
                        placeholder = { Text("Paste JSON Array here...", color = DuoGray) },
                        textStyle = LocalTextStyle.current.copy(color = Color.White),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DuoBlue,
                            unfocusedBorderColor = themeBorderColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (jsonText.trim().isEmpty()) {
                            Toast.makeText(context, "Input JSON is empty", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val result = viewModel.importJsonSentencePatterns(jsonText)
                        if (result.isSuccess) {
                            Toast.makeText(context, "Successfully imported ${result.getOrNull()} patterns!", Toast.LENGTH_SHORT).show()
                            showImportJsonDialog = false
                        } else {
                            Toast.makeText(context, "Parsing failed: ${result.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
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

    // C. Dialog: IMPORT CSV CONFIGURATORS
    if (showImportCsvDialog) {
        var csvText by remember { mutableStateOf("") }
        val sampleCsv = "pattern,cefrLevel,englishMeaning,banglaMeaning,structureRule,exampleSentence\n" +
                "\"Ich möchte ...\",\"A1\",\"I would like to...\",\"আমি ... চাই\",\"conjugated verb position 2, main at end\",\"Ich möchte gehen.\""

        AlertDialog(
            modifier = Modifier.dialogFadeScale(),
            onDismissRequest = { showImportCsvDialog = false },
            title = {
                Text(
                    text = "Import CSV Patterns",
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
                        text = "Paste comma-separated rows. Double quotes are recommended for headers or fields with internal characters:",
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
                            fontSize = 8.sp,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            color = Color.LightGray
                        )
                    }

                    OutlinedTextField(
                        value = csvText,
                        onValueChange = { csvText = it },
                        placeholder = { Text("Paste CSV records here...", color = DuoGray) },
                        textStyle = LocalTextStyle.current.copy(color = Color.White),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DuoOrange,
                            unfocusedBorderColor = themeBorderColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (csvText.trim().isEmpty()) {
                            Toast.makeText(context, "Input CSV is empty", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val result = viewModel.importCsvSentencePatterns(csvText)
                        if (result.isSuccess) {
                            Toast.makeText(context, "Successfully imported ${result.getOrNull()} patterns!", Toast.LENGTH_SHORT).show()
                            showImportCsvDialog = false
                        } else {
                            Toast.makeText(context, "CSV Parsing failed: ${result.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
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

    if (showPatternDetailsDialog != null) {
        PatternDetailsModal(
            pattern = showPatternDetailsDialog!!,
            onDismiss = { showPatternDetailsDialog = null },
            viewModel = viewModel
        )
    }
}

@Composable
fun PatternDetailsModal(
    pattern: SentencePatternEntity,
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
                        text = "PATTERN",
                        color = DuoOrange,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = pattern.pattern,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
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
                // I. Overview & Meanings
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
                            text = "STORY DETAILS & TRANSLATION",
                            color = DuoGray,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            letterSpacing = 0.5.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .background(DuoGreen.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "CEFR ${pattern.cefrLevel}",
                                    color = DuoGreen,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (pattern.clauseType.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .background(DuoBlue.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = pattern.clauseType,
                                        color = DuoBlue,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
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
                                text = pattern.englishMeaning,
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
                                text = pattern.banglaMeaning,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.LightGray
                            )
                        }
                    }
                }

                // II. Structure Rules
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
                            text = "STRUCTURAL SENTENCE ORDER",
                            color = DuoGray,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            letterSpacing = 0.5.sp
                        )
                        Divider(color = themeBorderColor, thickness = 1.dp)
                        Text(
                            text = pattern.structureRule,
                            fontSize = 14.sp,
                            color = Color.White,
                            lineHeight = 18.sp
                        )
                        
                        if (pattern.grammarPattern.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(DuoBlue.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                                    .padding(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Info, null, tint = DuoBlue, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Sub-pattern: ${pattern.grammarPattern}",
                                        fontSize = 11.sp,
                                        color = DuoBlue,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // III. AI Analysis / Rich Notes
                if (pattern.aiAnalysis.isNotEmpty()) {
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
                                text = "COMPREHENSIVE SYNTAX ANALYSIS",
                                color = DuoGray,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                letterSpacing = 0.5.sp
                            )
                            Divider(color = themeBorderColor, thickness = 1.dp)
                            Text(
                                text = pattern.aiAnalysis,
                                fontSize = 13.sp,
                                color = Color.White,
                                lineHeight = 17.sp
                            )
                        }
                    }
                }

                // IV. Example Sentence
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
                                onClick = { viewModel.speakGerman(pattern.exampleSentence) },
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
                                text = pattern.exampleSentence,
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
        modifier = Modifier.dialogFadeScale().border(2.dp, DuoOrange, RoundedCornerShape(24.dp)).testTag("pattern_details_dialog")
    )
}
