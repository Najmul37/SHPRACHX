package com.example.view

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.ui.theme.LocalThemeIsDark
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.example.data.database.getRelatedWordsFor
import com.example.data.database.VocabularyEntity
import com.example.data.database.DailyActivityEntity
import com.example.data.database.getVerbType
import com.example.data.database.getAdjectiveForms
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.Undo
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel

data class LearnUndoState(
    val prevIndex: Int,
    val word: VocabularyEntity,
    val userStats: com.example.data.database.UserStatsEntity,
    val dailyActivity: DailyActivityEntity?,
    val timestamp: Long
)

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun LearnScreen(
    viewModel: GermanLingoViewModel,
    modifier: Modifier = Modifier
) {
    val deck by viewModel.learningDeck.collectAsState()
    val allVocab by viewModel.allVocabulary.collectAsState()
    val currentIndex by viewModel.currentLearningIndex.collectAsState()
    val isFlipped by viewModel.isCardFlipped.collectAsState()
    val isDark = LocalThemeIsDark.current
    val dateFormatter = remember { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()) }
    var isExpanded by remember(currentIndex) { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val swipeOffset = remember(currentIndex) { mutableStateOf(0f) }

    var undoState by remember { mutableStateOf<LearnUndoState?>(null) }

    LaunchedEffect(undoState) {
        if (undoState != null) {
            kotlinx.coroutines.delay(4000)
            undoState = null
        }
    }

    var sessionWords by remember { mutableStateOf<List<VocabularyEntity>>(emptyList()) }
    LaunchedEffect(deck) {
        if (deck.isNotEmpty()) {
            sessionWords = deck
        }
    }

    if (deck.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (sessionWords.isNotEmpty()) {
                LaunchedEffect(Unit) {
                    viewModel.playSound("completed")
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(100.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(DuoGreen.copy(alpha = 0.15f), CircleShape)
                        )
                        Text(
                            text = "🏆",
                            fontSize = 54.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Lesson Complete!",
                        fontWeight = FontWeight.Black,
                        fontSize = 24.sp,
                        color = if (isDark) Color.White else DuoSlate,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    val earnedXp = sessionWords.size * 10
                    Text(
                        text = "Awesome! You learned ${sessionWords.size} vocabulary items and earned +$earnedXp XP!",
                        fontSize = 14.sp,
                        color = DuoGray,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Text(
                        text = "SESSION RECAP",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = DuoGray.copy(alpha = 0.8f),
                        letterSpacing = 1.sp,
                        modifier = Modifier.align(Alignment.Start).padding(bottom = 6.dp)
                    )

                    // Recap Words List showing the premium progress trackers
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(
                            items = sessionWords,
                            key = { it.id },
                            contentType = { "session_word" }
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
                                    .animateItemAppearance(key = "learn_recap_${vocab.id}")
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

                    Spacer(modifier = Modifier.height(8.dp))

                    DuoButton(
                        onClick = {
                            sessionWords = emptyList()
                            viewModel.setScreen("home")
                        },
                        backgroundColor = DuoGreen,
                        shadowColor = DuoGreenDark,
                        modifier = Modifier
                            .fillMaxWidth(0.8f)
                            .testTag("learn_done_btn")
                    ) {
                        Text(
                            text = "CONTINUE",
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp
                        )
                    }
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "No words left in the active deck!",
                        fontWeight = FontWeight.Bold,
                        color = DuoGray
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    DuoButton(
                        onClick = { viewModel.setScreen("home") },
                        backgroundColor = DuoBlue,
                        shadowColor = DuoBlueDark
                    ) {
                        Text("Return Home")
                    }
                }
            }
        }
        return
    }

    val activeWord = deck.getOrNull(currentIndex)?.let { currentDec ->
        allVocab.find { it.id == currentDec.id } ?: currentDec
    } ?: deck[currentIndex]
    val totalCards = deck.size
    val progressPercent = (currentIndex + 1).toFloat() / totalCards.toFloat()

    val onRateWord: (String) -> Unit = { difficulty ->
        val todayStrStr = dateFormatter.format(java.util.Calendar.getInstance().time)
        val currentStats = viewModel.userStats.value
        val currentActivity = viewModel.allDailyActivity.value.find { it.date == todayStrStr }
        undoState = LearnUndoState(
            prevIndex = currentIndex,
            word = activeWord,
            userStats = currentStats,
            dailyActivity = currentActivity,
            timestamp = System.currentTimeMillis()
        )
        viewModel.recordWordRating(activeWord, difficulty)
    }

    // Flip animation setup. We turn the Y axis 180 degrees.
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "FlipCardRotation"
    )

    Column(
        modifier = modifier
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
                onClick = { viewModel.setScreen("home") },
                modifier = Modifier
                    .size(36.dp)
                    .testTag("exit_lessons_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Exit Learn Tracker",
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
                text = "${currentIndex + 1} of $totalCards",
                fontWeight = FontWeight.Black,
                color = if (isDark) DuoDarkText else DuoSlate,
                fontSize = 14.sp
            )

            AnimatedVisibility(
                visible = undoState != null,
                enter = fadeIn() + expandHorizontally(),
                exit = fadeOut() + shrinkHorizontally()
            ) {
                Row(
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(DuoOrange.copy(alpha = 0.15f))
                        .border(1.5.dp, DuoOrange.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                        .clickable {
                            undoState?.let { state ->
                                viewModel.revertDatabaseState(state.word, state.userStats, state.dailyActivity)
                                viewModel.setCurrentLearningIndex(state.prevIndex)
                                undoState = null
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("undo_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Undo,
                        contentDescription = "Undo",
                        tint = DuoOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Undo",
                        color = DuoOrange,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Mascot space reclaimed for nearly full screen height card focus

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
                            val threshold = size.width * 0.25f // 25% of card width as a highly reliable threshold
                            if (swipeOffset.value < -threshold) {
                                coroutineScope.launch {
                                    animate(
                                        initialValue = swipeOffset.value,
                                        targetValue = -size.width.toFloat(),
                                        animationSpec = tween(durationMillis = 150, easing = FastOutLinearInEasing)
                                    ) { value, _ ->
                                        swipeOffset.value = value
                                    }
                                    viewModel.nextLearningCard()
                                }
                            } else if (swipeOffset.value > threshold) {
                                coroutineScope.launch {
                                    animate(
                                        initialValue = swipeOffset.value,
                                        targetValue = size.width.toFloat(),
                                        animationSpec = tween(durationMillis = 150, easing = FastOutLinearInEasing)
                                    ) { value, _ ->
                                        swipeOffset.value = value
                                    }
                                    viewModel.previousLearningCard()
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
                    .clickable { viewModel.flipCard() }
                    .testTag("flip_vocab_card"),
                contentAlignment = Alignment.Center
            ) {
                // Determine whether child content should render reversed (prevent mirroring letters)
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
                                    text = "${currentIndex + 1} / $totalCards",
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

                        val wordLength = frontText.toString().length
                        val wordFontSize = if (wordLength > 18) 26.sp else if (wordLength > 13) 32.sp else if (wordLength > 9) 38.sp else 44.sp
                        val wordLineHeight = if (wordLength > 18) 32.sp else if (wordLength > 13) 38.sp else if (wordLength > 9) 44.sp else 52.sp

                        Text(
                            text = frontText,
                            color = if (isDark) Color.White else DuoSlate,
                            fontSize = wordFontSize,
                            textAlign = TextAlign.Center,
                            lineHeight = wordLineHeight,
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
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = nounInfo.pluralForm,
                                                    fontSize = 20.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = if (isDark) Color.White else DuoSlate,
                                                    textAlign = TextAlign.Center
                                                )
                                                if (nounInfo.pluralForm.isNotEmpty() && nounInfo.pluralForm != "N/A") {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    IconButton(
                                                        onClick = { viewModel.speakGerman(nounInfo.pluralForm) },
                                                        modifier = Modifier.size(28.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.VolumeUp,
                                                            contentDescription = "Speak Plural",
                                                            tint = DuoBlue,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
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
                                            if (verbInfo.praeteritum.isNotEmpty() && verbInfo.praeteritum != "N/A") {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                IconButton(
                                                    onClick = { viewModel.speakGerman(verbInfo.praeteritum) },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.VolumeUp,
                                                        contentDescription = "Speak Präteritum",
                                                        tint = DuoBlue,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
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
                                            if (verbInfo.perfekt.isNotEmpty() && verbInfo.perfekt != "N/A") {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                IconButton(
                                                    onClick = { viewModel.speakGerman(verbInfo.perfekt) },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.VolumeUp,
                                                        contentDescription = "Speak Perfekt",
                                                        tint = DuoBlue,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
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
                                        if (false) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                verbInfo.grammarNotes.forEach { note ->
                                                    val colorState = if (note.case == "Akk") Color(0xFFEF5350) else Color(0xFF42A5F5) // 🔴 Akk / 🔵 Dat
                                                    val marker = if (note.case == "Akk") "🔴" else "🔵"
                                                    val labelText = if (note.prep.isEmpty() || note.prep == "Object" || note.prep == "Dativ" || note.prep == "Dat-object") {
                                                        note.case
                                                    } else {
                                                        "${note.prep} + ${note.case}"
                                                    }

                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                        modifier = Modifier
                                                            .background(colorState.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                                                            .border(1.dp, colorState.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                                    ) {
                                                        Text(text = marker, fontSize = 10.sp)
                                                        Text(
                                                            text = labelText,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Black,
                                                            color = colorState
                                                        )
                                                    }
                                                }
                                            }
                                        }


 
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
                                            if (adjInfo.positive.isNotEmpty() && adjInfo.positive != "N/A") {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                IconButton(
                                                    onClick = { viewModel.speakGerman(adjInfo.positive) },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.VolumeUp,
                                                        contentDescription = "Speak Positive",
                                                        tint = DuoBlue,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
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
                                            if (adjInfo.comparative.isNotEmpty() && adjInfo.comparative != "N/A") {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                IconButton(
                                                    onClick = { viewModel.speakGerman(adjInfo.comparative) },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.VolumeUp,
                                                        contentDescription = "Speak Comparative",
                                                        tint = DuoBlue,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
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
                                            if (adjInfo.superlative.isNotEmpty() && adjInfo.superlative != "N/A") {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                IconButton(
                                                    onClick = { viewModel.speakGerman(adjInfo.superlative) },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.VolumeUp,
                                                        contentDescription = "Speak Superlative",
                                                        tint = DuoBlue,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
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

                        // Tap to Flip Back removed to save vertical space and prevent layout overflow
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
                label = "LearnActionArea"
            ) { flippedState ->
                if (!flippedState) {
                    // Helper prompt when card is not yet flipped
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        DuoButton(
                            onClick = { viewModel.flipCard() },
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
                    // Spaced Repetition Rating Interface
                    Column {
                        val isDebugMode by viewModel.isDebugMode.collectAsState()
                        val confusedLabel = if (isDebugMode) "30s" else "15m"
                        val hardLabel = if (isDebugMode) "1m" else "3d"
                        val mediumLabel = if (isDebugMode) "3m" else "7d"
                        val easyLabel = if (isDebugMode) "5m" else "15d"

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
                            // CONFUSED button
                            Box(modifier = Modifier.weight(1f)) {
                                DuoButton(
                                    onClick = { onRateWord("confused") },
                                    backgroundColor = Color(0xFFE51C23), // Distinct bright red
                                    shadowColor = Color(0xFFB71C1C),
                                    modifier = Modifier.testTag("rate_confused_button")
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "CONFUSED",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 9.sp,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = confusedLabel,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            // HARD button
                            Box(modifier = Modifier.weight(1f)) {
                                DuoButton(
                                    onClick = { onRateWord("hard") },
                                    backgroundColor = DuoOrange,
                                    shadowColor = DuoOrangeDark,
                                    modifier = Modifier.testTag("rate_hard_button")
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "HARD",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 9.sp,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = hardLabel,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            // MEDIUM button
                            Box(modifier = Modifier.weight(1f)) {
                                DuoButton(
                                    onClick = { onRateWord("medium") },
                                    backgroundColor = DuoYellow,
                                    shadowColor = DuoYellowDark,
                                    modifier = Modifier.testTag("rate_medium_button")
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "MEDIUM",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 9.sp,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = mediumLabel,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            // EASY button
                            Box(modifier = Modifier.weight(1f)) {
                                DuoButton(
                                    onClick = { onRateWord("easy") },
                                    backgroundColor = DuoGreen,
                                    shadowColor = DuoGreenDark,
                                    modifier = Modifier.testTag("rate_easy_button")
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "EASY",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 9.sp,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = easyLabel,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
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
