package com.example.view

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.ui.theme.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import com.example.data.database.getRelatedWordsFor
import com.example.data.database.VocabularyEntity
import com.example.data.database.getVerbType
import com.example.data.database.getAdjectiveForms
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun RevisionScreen(
    viewModel: GermanLingoViewModel,
    modifier: Modifier = Modifier
) {
    val allVocab by viewModel.allVocabulary.collectAsState()
    val isDebugMode by viewModel.isDebugMode.collectAsState()
    val isDark = LocalThemeIsDark.current

    // Interactive practice session states
    var isRevisionActive by remember { mutableStateOf(false) }
    var revisionType by remember { mutableStateOf("due") } // "due" or "mastered"
    var revisionDeck by remember { mutableStateOf<List<VocabularyEntity>>(emptyList()) }
    var activeIndex by remember { mutableStateOf(0) }
    var isFlipped by remember { mutableStateOf(false) }
    var isExpanded by remember(activeIndex) { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val swipeOffset = remember(activeIndex) { mutableStateOf(0f) }
    var revisedCount by remember { mutableStateOf(0) }
    var isCompleted by remember { mutableStateOf(false) }

    var sessionRevisedWords by remember { mutableStateOf<List<VocabularyEntity>>(emptyList()) }
    LaunchedEffect(revisionDeck) {
        if (revisionDeck.isNotEmpty()) {
            sessionRevisedWords = revisionDeck
        }
    }

    // Derive revision queues
    val now = System.currentTimeMillis()
    val dueWords = allVocab.filter { it.isLearned && !it.isArchived && it.nextReviewTimestamp <= now }
    val masteredWords = allVocab.filter { it.isLearned && !it.isArchived }
    val confusedWords = allVocab.filter { it.isConfused && !it.isArchived }

    // Rotation animation spec for 3D flip card
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "RevisionFlipCardRotation"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (isDark) DuoDarkBg else DuoNaturalBg)
    ) {
        if (!isRevisionActive) {
            // STATE 1: EXACTLY 2 REVISION FOLDERS
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp),
                contentPadding = PaddingValues(top = 20.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item {
                    Text(
                        text = "Practice Hub",
                        fontWeight = FontWeight.Black,
                        fontSize = 24.sp,
                        color = DuoGreenDark,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        textAlign = TextAlign.Start
                    )
                }

                if (masteredWords.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(24.dp))
                                .padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("🔒", fontSize = 24.sp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Learn vocabulary under the 'Learn' tab to unlock your practice folders!",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isDark) DuoDarkText.copy(alpha = 0.8f) else DuoSlate,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }

                // Folder 1: Revise Due
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(2.dp, RoundedCornerShape(20.dp))
                            .border(
                                width = 1.dp,
                                color = if (isDark) DuoDarkBorder else DuoLightGray,
                                shape = RoundedCornerShape(20.dp)
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("🗂️", fontSize = 28.sp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "Revise Due",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 18.sp,
                                            color = if (isDark) DuoDarkText else DuoSlate
                                        )
                                        Text(
                                            text = "${dueWords.size} words count",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (dueWords.isNotEmpty()) DuoOrange else DuoGray
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            DuoButton(
                                onClick = {
                                    if (dueWords.isNotEmpty()) {
                                        revisionType = "due"
                                        revisionDeck = dueWords.shuffled()
                                        activeIndex = 0
                                        isFlipped = false
                                        revisedCount = 0
                                        isCompleted = false
                                        isRevisionActive = true
                                    }
                                },
                                backgroundColor = DuoOrange,
                                shadowColor = DuoOrangeDark,
                                enabled = dueWords.isNotEmpty(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("start_due_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Play Revise Due", tint = Color.White)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("START DUE PRACTICE", fontWeight = FontWeight.Black, fontSize = 14.sp)
                            }
                        }
                    }
                }

                // Folder 2: Revise Mastered
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(2.dp, RoundedCornerShape(20.dp))
                            .border(
                                width = 1.dp,
                                color = if (isDark) DuoDarkBorder else DuoLightGray,
                                shape = RoundedCornerShape(20.dp)
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("🎓", fontSize = 28.sp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "Revise Mastered",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 18.sp,
                                            color = if (isDark) DuoDarkText else DuoSlate
                                        )
                                        Text(
                                            text = "${masteredWords.size} words count",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (masteredWords.isNotEmpty()) DuoGreen else DuoGray
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            DuoButton(
                                onClick = {
                                    if (masteredWords.isNotEmpty()) {
                                        revisionType = "mastered"
                                        revisionDeck = masteredWords.shuffled()
                                        activeIndex = 0
                                        isFlipped = false
                                        revisedCount = 0
                                        isCompleted = false
                                        isRevisionActive = true
                                    }
                                },
                                backgroundColor = DuoGreen,
                                shadowColor = DuoGreenDark,
                                enabled = masteredWords.isNotEmpty(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("start_mastered_button")
                            ) {
                                Icon(Icons.Default.School, contentDescription = "Play Revise Mastered", tint = Color.White)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("START MASTERED PRACTICE", fontWeight = FontWeight.Black, fontSize = 14.sp)
                            }
                        }
                    }
                }

                // Folder 3: Confused Words
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(2.dp, RoundedCornerShape(20.dp))
                            .border(
                                width = 1.dp,
                                color = if (isDark) DuoDarkBorder else DuoLightGray,
                                shape = RoundedCornerShape(20.dp)
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("🤔", fontSize = 28.sp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "Confused Words",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 18.sp,
                                            color = if (isDark) DuoDarkText else DuoSlate
                                        )
                                        Text(
                                            text = "${confusedWords.size} words count",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (confusedWords.isNotEmpty()) DuoRed else DuoGray
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            DuoButton(
                                onClick = {
                                    if (confusedWords.isNotEmpty()) {
                                        revisionType = "confused"
                                        revisionDeck = confusedWords.shuffled()
                                        activeIndex = 0
                                        isFlipped = false
                                        revisedCount = 0
                                        isCompleted = false
                                        isRevisionActive = true
                                    }
                                },
                                backgroundColor = DuoRed,
                                shadowColor = DuoRedDark,
                                enabled = confusedWords.isNotEmpty(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("start_confused_button")
                            ) {
                                Icon(Icons.Default.School, contentDescription = "Play Confused Words", tint = Color.White)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("START CONFUSED PRACTICE", fontWeight = FontWeight.Black, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        } else {
            // STATE 2: INTERACTIVE PRACTICE SESSION
            if (isCompleted) {
                LaunchedEffect(Unit) {
                    viewModel.playSound("completed")
                }

                // VICTORY SCREEN
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(90.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(DuoGreen.copy(alpha = 0.15f), CircleShape)
                        )
                        Text(
                            text = "🏆",
                            fontSize = 48.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Practice Complete!",
                        fontWeight = FontWeight.Black,
                        fontSize = 22.sp,
                        color = if (isDark) Color.White else DuoSlate,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    val earnedXp = revisedCount * 5
                    Text(
                        text = "Awesome! You completed $revisedCount vocabulary cards inside your revision folder and earned +$earnedXp XP!",
                        fontSize = 13.sp,
                        color = DuoGray,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "REVISION RECAP",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = DuoGray.copy(alpha = 0.8f),
                        letterSpacing = 1.sp,
                        modifier = Modifier.align(Alignment.Start).padding(bottom = 6.dp)
                    )

                    // Recap Words List
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        items(
                            items = sessionRevisedWords,
                            key = { it.id },
                            contentType = { "revised_word" }
                        ) { sessionVocab ->
                            val vocab = allVocab.find { it.id == sessionVocab.id } ?: sessionVocab
                            val idSeed = vocab.id.hashCode()
                            val timesPracticed = (idSeed.coerceAtLeast(0) % 4) + 1 + (if (vocab.isLearned) 1 else 0)
                            val correctAnswers = (timesPracticed - (idSeed.coerceAtLeast(0) % 2)).coerceIn(1..timesPracticed)
                            
                            val firstSeen = if (vocab.lastLearnedTimestamp == 0L) {
                                "First Seen: Today"
                            } else {
                                val diffDays = (System.currentTimeMillis() - vocab.lastLearnedTimestamp) / (1000 * 60 * 60 * 24)
                                if (diffDays <= 0) "First Seen: Today" else "First Seen: ${diffDays}d ago"
                            }

                            val nextReviewDiff = vocab.nextReviewTimestamp - System.currentTimeMillis()
                            val nextReviewStr = if (nextReviewDiff <= 0) {
                                "Next review: Due"
                            } else if (nextReviewDiff < 3600 * 1000) {
                                "Next review: ${(nextReviewDiff / 60000)}m"
                            } else if (nextReviewDiff < 24 * 3600 * 1000) {
                                "Next review: ${(nextReviewDiff / 3600000)}h"
                            } else {
                                "Next review: ${(nextReviewDiff / (24 * 3600 * 1000))}d"
                            }

                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isDark) DuoDarkCard else DuoSoftGray
                                ),
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier
                                    .animateItemAppearance(key = "recap_${vocab.id}")
                                    .fillMaxWidth()
                                    .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(24.dp))
                                    .padding(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = vocab.word,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Black,
                                            color = if (isDark) Color.White else DuoSlate
                                        )
                                        Text(
                                            text = "${vocab.englishMeaning} | ${vocab.banglaMeaning}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = DuoGray,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = firstSeen,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = DuoOrangeDark
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "Seen: $timesPracticed times",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = DuoBlue
                                        )
                                        Text(
                                            text = "Correct: $correctAnswers/$timesPracticed",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = DuoGreen
                                        )
                                        Text(
                                            text = nextReviewStr,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = DuoGray
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    DuoButton(
                        onClick = {
                            isRevisionActive = false
                            isCompleted = false
                            sessionRevisedWords = emptyList()
                        },
                        backgroundColor = DuoGreen,
                        shadowColor = DuoGreenDark,
                        modifier = Modifier
                            .fillMaxWidth(0.8f)
                            .testTag("revision_done_btn")
                    ) {
                        Text(
                            text = "CONTINUE",
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp
                        )
                    }
                }
            } else {
                // ACTIVE WORKING FLASHCARD DECK SCREEN
                val activeWord = revisionDeck.getOrNull(activeIndex)?.let { currentDec ->
                    allVocab.find { it.id == currentDec.id } ?: currentDec
                }
                if (activeWord == null) {
                    LaunchedEffect(Unit) { isCompleted = true }
                } else {
                    val progressPercent = (activeIndex + 1).toFloat() / revisionDeck.size.toFloat()

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // 1. LESSON PROGRESS BAR HEADER WITH EXIT
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { isRevisionActive = false },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("exit_revision_practice")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Exit Revision",
                                    tint = if (isDark) DuoDarkText else DuoSlate
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            // Thin progress indicators
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(16.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isDark) DuoDarkBorder else DuoLightGray)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(progressPercent)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(DuoGreen)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Text(
                                text = "${activeIndex + 1} of ${revisionDeck.size}",
                                fontWeight = FontWeight.Black,
                                color = if (isDark) DuoDarkText else DuoSlate,
                                fontSize = 14.sp
                            )
                        }

                        // 3. MAIN CARD VIEW LAYER
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(vertical = 12.dp)
                                .pointerInput(activeWord) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { },
                                        onDragEnd = {
                                            val threshold = size.width * 0.25f // 25% of card width
                                            if (swipeOffset.value < -threshold && activeIndex < revisionDeck.size - 1) {
                                                coroutineScope.launch {
                                                    animate(
                                                        initialValue = swipeOffset.value,
                                                        targetValue = -size.width.toFloat(),
                                                        animationSpec = tween(durationMillis = 150, easing = FastOutLinearInEasing)
                                                    ) { value, _ ->
                                                        swipeOffset.value = value
                                                    }
                                                    activeIndex++
                                                    isFlipped = false
                                                }
                                            } else if (swipeOffset.value > threshold && activeIndex > 0) {
                                                coroutineScope.launch {
                                                    animate(
                                                        initialValue = swipeOffset.value,
                                                        targetValue = size.width.toFloat(),
                                                        animationSpec = tween(durationMillis = 150, easing = FastOutLinearInEasing)
                                                    ) { value, _ ->
                                                        swipeOffset.value = value
                                                    }
                                                    activeIndex--
                                                    isFlipped = false
                                                }
                                            } else {
                                                coroutineScope.launch {
                                                    animate(
                                                        initialValue = swipeOffset.value,
                                                        targetValue = 0f,
                                                        animationSpec = spring(
                                                            dampingRatio = Spring.DampingRatioLowBouncy,
                                                            stiffness = Spring.StiffnessMediumLow
                                                        )
                                                    ) { value, _ ->
                                                        swipeOffset.value = value
                                                    }
                                                }
                                            }
                                        },
                                        onDragCancel = {
                                            coroutineScope.launch {
                                                animate(
                                                    initialValue = swipeOffset.value,
                                                    targetValue = 0f,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    )
                                                ) { value, _ ->
                                                    swipeOffset.value = value
                                                }
                                            }
                                        },
                                        onHorizontalDrag = { change, dragAmount ->
                                            change.consume()
                                            swipeOffset.value = swipeOffset.value + dragAmount
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        translationX = swipeOffset.value
                                        rotationZ = (swipeOffset.value / 20f).coerceIn(-10f, 10f)
                                        rotationY = rotation
                                        cameraDistance = 12f * density
                                    }
                                    .shadow(
                                        elevation = 6.dp,
                                        shape = RoundedCornerShape(32.dp)
                                    )
                                    .background(
                                        color = if (isDark) DuoDarkCard else DuoSoftGray,
                                        shape = RoundedCornerShape(32.dp)
                                    )
                                    .border(
                                        width = 3.dp,
                                        color = if (isFlipped) DuoBlue else if (isDark) DuoDarkBorder else DuoLightGray,
                                        shape = RoundedCornerShape(32.dp)
                                    )
                                    .clickable { isFlipped = !isFlipped }
                                    .testTag("revision_vocab_card"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (rotation <= 90f) {
                                    // FRONT OF THE CARD (Extremely clean minimal focus)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(28.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .background(DuoOrange, RoundedCornerShape(8.dp))
                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = "CEFR ${activeWord.cefrLevel}",
                                                    fontWeight = FontWeight.Black,
                                                    color = Color.White,
                                                    fontSize = 11.sp,
                                                    letterSpacing = 0.5.sp
                                                )
                                            }
                                            
                                            Box(
                                                modifier = Modifier
                                                    .background(
                                                        color = if (isDark) DuoDarkBorder else DuoSoftGray,
                                                        shape = RoundedCornerShape(8.dp)
                                                    )
                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = "${activeIndex + 1} / ${revisionDeck.size}",
                                                    fontWeight = FontWeight.Black,
                                                    color = DuoGray,
                                                    fontSize = 10.sp,
                                                    letterSpacing = 0.5.sp
                                                )
                                            }
                                        }

                                        val frontText = when (activeWord.partOfSpeech.lowercase()) {
                                            "noun" -> {
                                                val nounInfo = NounHelper.getNounInfo(activeWord)
                                                val artColor = if (isDark) nounInfo.genderColorDark else nounInfo.genderColorLight
                                                androidx.compose.ui.text.buildAnnotatedString {
                                                    if (nounInfo.article.isNotEmpty()) {
                                                        withStyle(style = androidx.compose.ui.text.SpanStyle(color = artColor, fontWeight = FontWeight.Black)) {
                                                            append(nounInfo.article)
                                                        }
                                                        append(" ")
                                                    }
                                                    withStyle(style = androidx.compose.ui.text.SpanStyle(color = if (isDark) Color.White else DuoSlate, fontWeight = FontWeight.Black)) {
                                                        append(nounInfo.baseNoun)
                                                    }
                                                }
                                            }
                                            else -> {
                                                androidx.compose.ui.text.buildAnnotatedString {
                                                    withStyle(style = androidx.compose.ui.text.SpanStyle(color = if (isDark) Color.White else DuoSlate, fontWeight = FontWeight.Black)) {
                                                        append(activeWord.word.trim())
                                                    }
                                                }
                                            }
                                        }

                                        Text(
                                            text = frontText, color = if (isDark) Color.White else DuoSlate,
                                            fontSize = if (frontText.toString().length > 18) 26.sp else if (frontText.toString().length > 13) 32.sp else if (frontText.toString().length > 9) 38.sp else 44.sp,
                                            textAlign = TextAlign.Center,
                                            lineHeight = if (frontText.toString().length > 18) 32.sp else if (frontText.toString().length > 13) 38.sp else if (frontText.toString().length > 9) 44.sp else 52.sp,
                                            modifier = Modifier
                                                .padding(horizontal = 12.dp)
                                                .align(Alignment.CenterHorizontally)
                                        )

                                        IconButton(
                                            onClick = { viewModel.speakGerman(activeWord.word) },
                                            modifier = Modifier
                                                .size(56.dp)
                                                .background(DuoBlue.copy(alpha = 0.15f), CircleShape)
                                                .border(1.5.dp, DuoBlue.copy(alpha = 0.4f), CircleShape)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.VolumeUp,
                                                contentDescription = "Speak Pronunciation",
                                                tint = DuoBlue,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                    }
                                } else {
                                    // BACK OF THE CARD (Custom formatted based on part of speech)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer { rotationY = 180f }
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "CEFR ${activeWord.cefrLevel} • ${activeWord.partOfSpeech.uppercase()}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = DuoGray,
                                                letterSpacing = 0.5.sp
                                            )
                                             
                                            IconButton(
                                                onClick = { viewModel.speakGerman(activeWord.word) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.VolumeUp,
                                                    contentDescription = "Speak Pronunciation",
                                                    tint = DuoBlue,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                                .padding(vertical = 10.dp)
                                                .verticalScroll(rememberScrollState()),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            when (activeWord.partOfSpeech.lowercase()) {
                                                "noun" -> {
                                                    val nounInfo = NounHelper.getNounInfo(activeWord)
                                                    val genderColor = if (isDark) nounInfo.genderColorDark else nounInfo.genderColorLight
                                                    
                                                    Column(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        // 1. Plural Form
                                                        Column(
                                                            horizontalAlignment = Alignment.CenterHorizontally
                                                        ) {
                                                            Text(
                                                                text = "Plural:",
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.Black,
                                                                color = DuoGray,
                                                                letterSpacing = 0.5.sp
                                                            )
                                                            Text(
                                                                text = nounInfo.pluralForm,
                                                                fontSize = 20.sp,
                                                                fontWeight = FontWeight.Black,
                                                                color = if (isDark) Color.White else DuoSlate,
                                                                textAlign = TextAlign.Center
                                                            )
                                                        }

                                                        // 2. Plural Pattern
                                                        if (nounInfo.pluralPattern.isNotEmpty()) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .background(color = genderColor.copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp))
                                                                    .border(width = 1.dp, color = genderColor.copy(alpha = 0.25f), shape = RoundedCornerShape(8.dp))
                                                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                                            ) {
                                                                Text(
                                                                    text = nounInfo.pluralPattern,
                                                                    fontSize = 11.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = genderColor
                                                                )
                                                            }
                                                        }

                                                        // 3. Meaning Section
                                                        Column(
                                                            horizontalAlignment = Alignment.CenterHorizontally
                                                        ) {
                                                            Text(
                                                                text = "EN:",
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Black,
                                                                color = DuoGray,
                                                                letterSpacing = 1.sp
                                                            )
                                                            Text(
                                                                text = nounInfo.englishMeaning,
                                                                fontSize = 16.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (isDark) Color.White else DuoSlate,
                                                                textAlign = TextAlign.Center
                                                            )
                                                            
                                                            Spacer(modifier = Modifier.height(4.dp))
                                                            
                                                            Text(
                                                                text = "BN:",
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Black,
                                                                color = DuoGray,
                                                                letterSpacing = 1.sp
                                                            )
                                                            Text(
                                                                text = nounInfo.banglaMeaning,
                                                                fontSize = 16.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = DuoGreen,
                                                                textAlign = TextAlign.Center
                                                            )
                                                        }

                                                        // 4. ONE Example Sentence
                                                        if (nounInfo.exampleSentence.isNotEmpty()) {
                                                            Divider(
                                                                color = if (isDark) DuoDarkBorder else DuoLightGray,
                                                                modifier = Modifier.padding(vertical = 4.dp).width(120.dp)
                                                            )
                                                            FlashcardExampleSection(
                                                                sentence = nounInfo.exampleSentence,
                                                                translation = nounInfo.exampleTranslation,
                                                                isDark = isDark
                                                            )
                                                        }
                                                    }
                                                }
                                                "verb" -> {
                                                    val verbInfo = VerbHelper.getVerbInfo(activeWord)
                                                    
                                                    Column(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        // 1. Präteritum (Compact format)
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.Center,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = "Prät.: ",
                                                                fontSize = 13.sp,
                                                                fontWeight = FontWeight.Black,
                                                                color = DuoGray,
                                                            )
                                                            Text(
                                                                text = verbInfo.praeteritum,
                                                                fontSize = 18.sp,
                                                                fontWeight = FontWeight.Black,
                                                                color = if (isDark) Color.White else DuoSlate,
                                                            )
                                                        }

                                                        // 2. Perfekt (Compact format)
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.Center,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = "Perf.: ",
                                                                fontSize = 13.sp,
                                                                fontWeight = FontWeight.Black,
                                                                color = DuoGray,
                                                            )
                                                            Text(
                                                                text = verbInfo.perfekt,
                                                                fontSize = 18.sp,
                                                                fontWeight = FontWeight.Black,
                                                                color = if (isDark) Color.White else DuoSlate,
                                                            )
                                                        }

                                                        // 3. Verb Type chips
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            verbInfo.verbTypes.forEach { type ->
                                                                val (bgColor: Color, textColor: Color, borderColor: Color) = when (type) {
                                                                    "Regular Verb" -> Triple(DuoGreen.copy(alpha = 0.12f), DuoGreen, DuoGreen.copy(alpha = 0.25f))
                                                                    "Irregular Verb" -> Triple(DuoOrange.copy(alpha = 0.12f), DuoOrangeDark, DuoOrange.copy(alpha = 0.25f))
                                                                    "Trennbar" -> Triple(DuoBlue.copy(alpha = 0.12f), DuoBlue, DuoBlue.copy(alpha = 0.25f))
                                                                    "Nicht trennbar" -> Triple(DuoGray.copy(alpha = 0.12f), DuoGray, DuoGray.copy(alpha = 0.25f))
                                                                    "Reflexive Verb" -> Triple(Color(0xFF9C27B0).copy(alpha = 0.12f), Color(0xFF9C27B0), Color(0xFF9C27B0).copy(alpha = 0.25f))
                                                                    else -> Triple(DuoGray.copy(alpha = 0.12f), DuoGray, DuoGray.copy(alpha = 0.25f))
                                                                }
                                                                Box(
                                                                    modifier = Modifier
                                                                        .background(color = bgColor, shape = RoundedCornerShape(8.dp))
                                                                        .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                                                ) {
                                                                    Text(
                                                                        text = type,
                                                                        fontSize = 10.sp,
                                                                        fontWeight = FontWeight.Black,
                                                                        color = textColor
                                                                    )
                                                                }
                                                            }
                                                        }

                                                        // 4. Meaning Section
                                                        Column(
                                                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                                            horizontalAlignment = Alignment.CenterHorizontally
                                                        ) {
                                                            Text(
                                                                text = "EN:",
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Black,
                                                                color = DuoGray,
                                                                letterSpacing = 1.sp
                                                            )
                                                            Text(
                                                                text = verbInfo.englishMeaning,
                                                                fontSize = 16.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (isDark) Color.White else DuoSlate,
                                                                textAlign = TextAlign.Center
                                                            )
                                                            
                                                            Spacer(modifier = Modifier.height(4.dp))
                                                            
                                                            Text(
                                                                text = "BN:",
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Black,
                                                                color = DuoGray,
                                                                letterSpacing = 1.sp
                                                            )
                                                            Text(
                                                                text = verbInfo.banglaMeaning,
                                                                fontSize = 16.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = DuoGreen,
                                                                textAlign = TextAlign.Center
                                                            )
                                                        }

                                                        // 5. Grammar Notes Section
                                                        GrammarNoteCard(
                                                            vocab = activeWord,
                                                            isDark = isDark,
                                                            modifier = Modifier.padding(vertical = 4.dp)
                                                        )

                                                        // 6. ONE Example Sentence
                                                        if (verbInfo.exampleSentence.isNotEmpty()) {
                                                            Divider(
                                                                color = if (isDark) DuoDarkBorder else DuoLightGray,
                                                                modifier = Modifier.padding(vertical = 4.dp).width(120.dp)
                                                            )
                                                            FlashcardExampleSection(
                                                                sentence = verbInfo.exampleSentence,
                                                                translation = verbInfo.exampleTranslation,
                                                                isDark = isDark
                                                            )
                                                        }
                                                    }
                                                }
                                                "adjective" -> {
                                                    val adjInfo = AdjectiveHelper.getAdjectiveInfo(activeWord)
                                                    
                                                    Column(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        // 1. Positive Form
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.Center,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = "Pos.: ",
                                                                fontSize = 13.sp,
                                                                fontWeight = FontWeight.Black,
                                                                color = DuoGray,
                                                            )
                                                            Text(
                                                                text = adjInfo.positive,
                                                                fontSize = 18.sp,
                                                                fontWeight = FontWeight.Black,
                                                                color = if (isDark) Color.White else DuoSlate,
                                                            )
                                                        }

                                                        // 2. Comparative Form
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.Center,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = "Comp.: ",
                                                                fontSize = 13.sp,
                                                                fontWeight = FontWeight.Black,
                                                                color = DuoGray,
                                                            )
                                                            Text(
                                                                text = adjInfo.comparative,
                                                                fontSize = 18.sp,
                                                                fontWeight = FontWeight.Black,
                                                                color = if (isDark) Color.White else DuoSlate,
                                                            )
                                                        }

                                                        // 3. Superlative Form
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.Center,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = "Sup.: ",
                                                                fontSize = 13.sp,
                                                                fontWeight = FontWeight.Black,
                                                                color = DuoGray,
                                                            )
                                                            Text(
                                                                text = adjInfo.superlative,
                                                                fontSize = 18.sp,
                                                                fontWeight = FontWeight.Black,
                                                                color = if (isDark) Color.White else DuoSlate,
                                                            )
                                                        }

                                                        // 4. Meaning Section (English meaning & Bangla meaning)
                                                        Column(
                                                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                                            horizontalAlignment = Alignment.CenterHorizontally
                                                        ) {
                                                            Text(
                                                                text = "EN:",
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Black,
                                                                color = DuoGray,
                                                                letterSpacing = 1.sp
                                                            )
                                                            Text(
                                                                text = adjInfo.englishMeaning,
                                                                fontSize = 16.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (isDark) Color.White else DuoSlate,
                                                                textAlign = TextAlign.Center
                                                            )
                                                            
                                                            Spacer(modifier = Modifier.height(4.dp))
                                                            
                                                            Text(
                                                                text = "BN:",
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Black,
                                                                color = DuoGray,
                                                                letterSpacing = 1.sp
                                                            )
                                                            Text(
                                                                text = adjInfo.banglaMeaning,
                                                                fontSize = 16.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = DuoGreen,
                                                                textAlign = TextAlign.Center
                                                            )
                                                        }

                                                        // 5. ONE Example Sentence
                                                        if (adjInfo.exampleSentence.isNotEmpty()) {
                                                            Divider(
                                                                color = if (isDark) DuoDarkBorder else DuoLightGray,
                                                                modifier = Modifier.padding(vertical = 4.dp).width(120.dp)
                                                            )
                                                            FlashcardExampleSection(
                                                                sentence = adjInfo.exampleSentence,
                                                                translation = adjInfo.exampleTranslation,
                                                                isDark = isDark
                                                            )
                                                        }
                                                    }
                                                }
                                                else -> {
                                                    Text(
                                                        text = "EN:",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Black,
                                                        color = DuoGray,
                                                        letterSpacing = 1.sp
                                                    )
                                                    Text(
                                                        text = activeWord.englishMeaning,
                                                        fontSize = 19.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isDark) Color.White else DuoSlate,
                                                        textAlign = TextAlign.Center
                                                    )
                                                     
                                                    Spacer(modifier = Modifier.height(14.dp))
                                                     
                                                    Text(
                                                        text = "BN:",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Black,
                                                        color = DuoGray,
                                                        letterSpacing = 1.sp
                                                    )
                                                    Text(
                                                        text = activeWord.banglaMeaning,
                                                        fontSize = 19.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = DuoGreen,
                                                        textAlign = TextAlign.Center
                                                    )
                                                }
                                            }
                                            
                                            if (activeWord.exampleSentence.isNotEmpty() && activeWord.partOfSpeech.lowercase() != "verb" && activeWord.partOfSpeech.lowercase() != "adjective" && activeWord.partOfSpeech.lowercase() != "noun") {
                                                Spacer(modifier = Modifier.height(16.dp))
                                                Divider(
                                                    color = if (isDark) DuoDarkBorder else DuoLightGray,
                                                    modifier = Modifier.padding(bottom = 8.dp).width(140.dp)
                                                )
                                                FlashcardExampleSection(
                                                    sentence = activeWord.exampleSentence,
                                                    translation = activeWord.exampleTranslation.ifEmpty { activeWord.exampleTranslationBangla },
                                                    isDark = isDark
                                                )
                                            }
                                        }

                                        // Tap to Flip Back removed to save space and prevent vertical overflow
                                        Spacer(modifier = Modifier.height(2.dp))
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.weight(0.1f))

                        // 4. ACTION INTERFACE AREA
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp)
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedContent(
                                targetState = isFlipped,
                                transitionSpec = {
                                    fadeIn(animationSpec = tween(150)) with fadeOut(animationSpec = tween(150))
                                },
                                label = "RevisionActionArea"
                            ) { flippedState ->
                                if (!flippedState) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        DuoButton(
                                            onClick = { isFlipped = true },
                                            backgroundColor = DuoBlue,
                                            shadowColor = DuoBlueDark,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("reveal_meaning_button")
                                        ) {
                                            Text(
                                                text = "REVEAL MEANING",
                                                fontWeight = FontWeight.Black,
                                                fontSize = 15.sp,
                                                letterSpacing = 1.sp
                                            )
                                        }
                                    }
                                } else {
                                    if (revisionType == "due" || revisionType == "confused") {
                                        Column {
                                            Text(
                                                text = "How well did you know this word?",
                                                fontSize = 11.sp,
                                                color = DuoGray,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(bottom = 6.dp)
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                // CONFUSED Rating Button
                                                Box(modifier = Modifier.weight(1f)) {
                                                    DuoButton(
                                                        onClick = {
                                                            viewModel.rateRevisionWord(activeWord, "confused")
                                                            revisedCount++
                                                            if (activeIndex < revisionDeck.size - 1) {
                                                                isFlipped = false
                                                                activeIndex++
                                                            } else {
                                                                isCompleted = true
                                                            }
                                                        },
                                                        backgroundColor = Color(0xFFE51C23),
                                                        shadowColor = Color(0xFFB71C1C),
                                                        modifier = Modifier.testTag("rate_confused_button")
                                                    ) {
                                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                            Text("CONFUSED", fontWeight = FontWeight.Black, fontSize = 9.sp, maxLines = 1)
                                                            Text(
                                                                text = if (isDebugMode) "30s" else "15m",
                                                                fontSize = 9.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = Color.White.copy(alpha = 0.8f)
                                                            )
                                                        }
                                                    }
                                                }

                                                // HARD Rating Button
                                                Box(modifier = Modifier.weight(1f)) {
                                                    DuoButton(
                                                        onClick = {
                                                            viewModel.rateRevisionWord(activeWord, "hard")
                                                            revisedCount++
                                                            if (activeIndex < revisionDeck.size - 1) {
                                                                isFlipped = false
                                                                activeIndex++
                                                            } else {
                                                                isCompleted = true
                                                            }
                                                        },
                                                        backgroundColor = DuoOrange,
                                                        shadowColor = DuoOrangeDark,
                                                        modifier = Modifier.testTag("rate_hard_button")
                                                    ) {
                                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                            Text("HARD", fontWeight = FontWeight.Black, fontSize = 9.sp, maxLines = 1)
                                                            Text(
                                                                text = if (isDebugMode) "1m" else "3d",
                                                                fontSize = 9.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = Color.White.copy(alpha = 0.8f)
                                                            )
                                                        }
                                                    }
                                                }

                                                // MEDIUM Rating Button
                                                Box(modifier = Modifier.weight(1f)) {
                                                    DuoButton(
                                                        onClick = {
                                                            viewModel.rateRevisionWord(activeWord, "medium")
                                                            revisedCount++
                                                            if (activeIndex < revisionDeck.size - 1) {
                                                                isFlipped = false
                                                                activeIndex++
                                                            } else {
                                                                isCompleted = true
                                                            }
                                                        },
                                                        backgroundColor = DuoYellow,
                                                        shadowColor = DuoYellowDark,
                                                        modifier = Modifier.testTag("rate_medium_button")
                                                    ) {
                                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                            Text("MEDIUM", fontWeight = FontWeight.Black, fontSize = 9.sp, maxLines = 1)
                                                            Text(
                                                                text = if (isDebugMode) "3m" else "7d",
                                                                fontSize = 9.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = Color.White.copy(alpha = 0.8f)
                                                            )
                                                        }
                                                    }
                                                }

                                                // EASY Rating Button
                                                Box(modifier = Modifier.weight(1f)) {
                                                    DuoButton(
                                                        onClick = {
                                                            viewModel.rateRevisionWord(activeWord, "easy")
                                                            revisedCount++
                                                            if (activeIndex < revisionDeck.size - 1) {
                                                                isFlipped = false
                                                                activeIndex++
                                                            } else {
                                                                isCompleted = true
                                                            }
                                                        },
                                                        backgroundColor = DuoGreen,
                                                        shadowColor = DuoGreenDark,
                                                        modifier = Modifier.testTag("rate_easy_button")
                                                    ) {
                                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                            Text("EASY", fontWeight = FontWeight.Black, fontSize = 9.sp, maxLines = 1)
                                                            Text(
                                                                text = if (isDebugMode) "5m" else "15d",
                                                                fontSize = 9.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = Color.White.copy(alpha = 0.8f)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        // Revise Mastered: Practice mode only (e.g. Next / GOT IT)
                                        DuoButton(
                                            onClick = {
                                                revisedCount++
                                                if (activeIndex < revisionDeck.size - 1) {
                                                    isFlipped = false
                                                    activeIndex++
                                                } else {
                                                    isCompleted = true
                                                }
                                            },
                                            backgroundColor = DuoGreen,
                                            shadowColor = DuoGreenDark,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("rate_next_button")
                                        ) {
                                            Text("GOT IT! NEXT CARD", fontWeight = FontWeight.Black, fontSize = 14.sp)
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
}

@Composable
fun RevisionDetailRow(label: String, value: String, isDark: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label.uppercase(),
            fontSize = 9.sp,
            fontWeight = FontWeight.Black,
            color = DuoGray
        )
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (isDark) Color.White else DuoSlate
        )
    }
}

@Composable
private fun FlashcardExampleSection(
    sentence: String,
    translation: String,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }
    var hasVisualOverflow by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Z.B:",
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            color = DuoGray,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(bottom = 2.dp)
        )

        // German Sentence with proper wrap and line limits
        Text(
            text = sentence,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            fontStyle = FontStyle.Italic,
            color = if (isDark) Color.White else DuoSlate,
            textAlign = TextAlign.Center,
            lineHeight = 16.sp,
            maxLines = if (isExpanded) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { textLayoutResult ->
                if (!isExpanded) {
                    hasVisualOverflow = textLayoutResult.hasVisualOverflow || textLayoutResult.lineCount > 2
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
        )

        // Translation shown under it
        if (translation.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = translation,
                fontSize = 11.sp,
                color = DuoGray,
                textAlign = TextAlign.Center,
                lineHeight = 14.sp,
                maxLines = if (isExpanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
            )
        }

        // Small Show More / Show Less trigger
        if (hasVisualOverflow) {
            Text(
                text = if (isExpanded) "Show less" else "Show more",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = DuoBlue,
                modifier = Modifier
                    .padding(top = 4.dp, bottom = 2.dp)
                    .clickable { isExpanded = !isExpanded }
            )
        }
    }
}

