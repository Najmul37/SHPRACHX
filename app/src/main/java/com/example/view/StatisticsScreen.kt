package com.example.view

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import com.example.ui.theme.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel

// Active learning calendar and heatmap imports
import com.example.data.database.DailyActivityEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.ArrayList

@Composable
fun StatisticsScreen(
    viewModel: GermanLingoViewModel,
    modifier: Modifier = Modifier
) {
    val userStats by viewModel.userStats.collectAsState()
    val allVocab by viewModel.allVocabulary.collectAsState()
    val isDark = LocalThemeIsDark.current

    var showResetDialog by remember { mutableStateOf(false) }

    // Aggregate vocab facts (including archived words in raw learning stats as requested)
    val masteredList = allVocab.filter { it.isLearned }
    val totalMastered = masteredList.size
    
    // Sort words by Parts Of Speech (POS)
    val totalNouns = allVocab.count { it.partOfSpeech == "Noun" }
    val nounsMastered = masteredList.count { it.partOfSpeech == "Noun" }

    val totalVerbs = allVocab.count { it.partOfSpeech == "Verb" }
    val verbsMastered = masteredList.count { it.partOfSpeech == "Verb" }

    val totalAdjectives = allVocab.count { it.partOfSpeech == "Adjective" }
    val adjectivesMastered = masteredList.count { it.partOfSpeech == "Adjective" }

    val totalOthers = allVocab.count { it.partOfSpeech == "Other" }
    val othersMastered = masteredList.count { it.partOfSpeech == "Other" }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 0. ACTIVE PROGRESS HEATMAP CARD
        item {
            LearningHeatmapCard(viewModel = viewModel)
        }

        // 1. STATS METRIC BOARD (Grid columns)
        item {
            Column {
                Text(
                    text = "Your Achievements Scoreboard",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isDark) DuoDarkText else DuoSlate,
                    modifier = Modifier.padding(bottom = 10.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // STREAK CARD
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDark) DuoDarkCard else DuoOrangeLight
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .border(width = 2.dp, color = DuoOrange, shape = RoundedCornerShape(24.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "🔥 STREAK",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = DuoOrangeDark,
                                letterSpacing = 0.5.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${userStats.streak} Days",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isDark) DuoDarkText else DuoOrangeDark
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Consecutive active days",
                                fontSize = 9.sp,
                                color = DuoGray,
                                textAlign = TextAlign.Center,
                                lineHeight = 12.sp
                            )
                        }
                    }

                    // TOTAL XP CARD
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDark) DuoDarkCard else DuoBlueLight.copy(alpha = 0.4f)
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .border(width = 2.dp, color = DuoBlue, shape = RoundedCornerShape(24.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "👑 TOTAL XP",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = DuoBlueDark,
                                letterSpacing = 0.5.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${userStats.xp} XP",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isDark) DuoDarkText else DuoBlueDark
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Points earned in lessons",
                                fontSize = 9.sp,
                                color = DuoGray,
                                textAlign = TextAlign.Center,
                                lineHeight = 12.sp
                            )
                        }
                    }

                    // MASTERED WORDS CARD
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDark) DuoDarkCard else DuoGreenLight.copy(alpha = 0.3f)
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .border(width = 2.dp, color = DuoGreen, shape = RoundedCornerShape(24.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "📚 MASTERED",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = DuoGreenDark,
                                letterSpacing = 0.5.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "$totalMastered Words",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isDark) DuoDarkText else DuoGreenDark
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Learned vocab count",
                                fontSize = 9.sp,
                                color = DuoGray,
                                textAlign = TextAlign.Center,
                                lineHeight = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // 2. REQUIRED VOCABULARY PARTS OF SPEECH DISTRIBUTION ANALYSIS
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isDark) DuoDarkCard else DuoSoftGray
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(elevation = 3.dp, shape = RoundedCornerShape(20.dp))
                    .border(
                        width = 1.dp,
                        color = if (isDark) DuoDarkBorder else DuoLightGray,
                        shape = RoundedCornerShape(20.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "German Vocabulary Distribution",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = if (isDark) DuoDarkText else DuoSlate
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "The database is perfectly structured according to CEFR speech and frequency guidelines:",
                        fontSize = 11.sp,
                        color = DuoGray,
                        lineHeight = 15.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Dynamic breakdown table of targets vs learned
                    val specCategories = listOf(
                        Quadruple("Nouns", "Noun", 40, nounsMastered, totalNouns, DuoOrange),
                        Quadruple("Verbs", "Verb", 30, verbsMastered, totalVerbs, DuoBlue),
                        Quadruple("Adjectives", "Adjective", 20, adjectivesMastered, totalAdjectives, DuoGreen),
                        Quadruple("Others", "Other", 10, othersMastered, totalOthers, DuoYellow)
                    )

                    specCategories.forEach { (title, codeField, targetRatio, learnedCount, totalCount, visualCol) ->
                        val ratioDecimal = if (totalCount > 0) {
                            (learnedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(visualCol)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "$title ($targetRatio% Target Ratio)",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (isDark) DuoDarkText else DuoSlate
                                    )
                                }

                                Text(
                                    text = "$learnedCount learned of $totalCount",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DuoGray
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))

                            // Customized segmented/layered progress track
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (isDark) DuoDarkBorder else DuoLightGray)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(ratioDecimal)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(visualCol)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. SECURED RESET BUTTON SECTION
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isDark) DuoDarkCard else DuoSoftGray
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = if (isDark) DuoDarkBorder else DuoLightGray,
                        shape = RoundedCornerShape(24.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Reset All Learn Statistics",
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) DuoDarkText else DuoSlate,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Want to restart your German learning journey? Clearing stats will completely wipe your XP, streak history, and set all words back to unlearned status.",
                        fontSize = 11.sp,
                        color = DuoGray,
                        textAlign = TextAlign.Center,
                        lineHeight = 15.sp,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    DuoButton(
                        onClick = { showResetDialog = true },
                        backgroundColor = DuoRed,
                        shadowColor = DuoRedDark,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .testTag("reset_progress_trigger_btn")
                    ) {
                        Icon(Icons.Default.DeleteForever, "Clear Stats", tint = Color.White)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("RESET PROGRESS", fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }
                }
            }
        }
    }

    // CONFIRMATION DIALOG BOX
    if (showResetDialog) {
        Dialog(onDismissRequest = { showResetDialog = false }) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isDark) DuoDarkCard else DuoSoftGray
                ),
                modifier = Modifier
                    .dialogFadeScale()
                    .border(width = 2.dp, color = DuoRed, shape = RoundedCornerShape(20.dp))
                    .padding(8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .background(DuoRedLight, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("⚠️", fontSize = 28.sp)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Are you absolutely sure?",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        color = DuoRedDark,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "This action is irreversible! You will lose all your streak counts ($userStats.streak days) and accumulated $userStats.xp XP.",
                        fontSize = 12.sp,
                        color = DuoGray,
                        textAlign = TextAlign.Center,
                        lineHeight = 16.sp
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DuoButton(
                            onClick = { showResetDialog = false },
                            backgroundColor = DuoLightGray,
                            shadowColor = DuoGray,
                            contentColor = DuoSlate,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("ABORT", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }

                        DuoButton(
                            onClick = {
                                viewModel.resetProgress()
                                showResetDialog = false
                            },
                            backgroundColor = DuoRed,
                            shadowColor = DuoRedDark,
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("reset_progress_confirm_btn")
                        ) {
                            Text("YES, WIPE ALL", fontWeight = FontWeight.Black, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

// Custom data container for POS analysis
data class Quadruple<A, B, C, D, E, F>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E,
    val sixth: F
)

@Composable
fun LearningHeatmapCard(
    viewModel: GermanLingoViewModel,
    modifier: Modifier = Modifier
) {
    val isDark = LocalThemeIsDark.current
    val userStats by viewModel.userStats.collectAsState()
    val allDailyActivity by viewModel.allDailyActivity.collectAsState()
    
    val activityMap = remember(allDailyActivity) {
        allDailyActivity.associateBy { it.date }
    }
    
    val kDf = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    val displayDf = remember { SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()) }
    val monthDf = remember { SimpleDateFormat("MMM", Locale.getDefault()) }
    
    val todayStr = remember {
        val cal = Calendar.getInstance()
        kDf.format(cal.time)
    }
    
    var selectedDateStr by remember { mutableStateOf(todayStr) }
    
    // Core calendar math for 15 weeks (105 days) starting from Sunday of 15 weeks ago
    val heatmapCells = remember {
        val list = ArrayList<String>()
        val cal = Calendar.getInstance()
        cal.add(Calendar.WEEK_OF_YEAR, -14)
        cal.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
        for (i in 0 until 105) {
            list.add(kDf.format(cal.time))
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        list
    }
    
    val startCalendar = remember {
        val cal = Calendar.getInstance()
        cal.add(Calendar.WEEK_OF_YEAR, -14)
        cal.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
        cal
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray
        ),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 3.dp, shape = RoundedCornerShape(20.dp))
            .border(
                width = 2.dp,
                color = if (isDark) DuoDarkBorder else DuoLightGray,
                shape = RoundedCornerShape(20.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.DateRange,
                    contentDescription = "Calendar",
                    tint = DuoGreen,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Learning Streak & Heatmap",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    color = if (isDark) DuoDarkText else DuoSlate
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // Streak side-by-side block
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Current Streak
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDark) DuoDarkSurface else DuoSoftGray
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .border(
                            width = 1.dp,
                            color = if (isDark) DuoDarkBorder else DuoLightGray,
                            shape = RoundedCornerShape(12.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🔥",
                            fontSize = 20.sp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = "Current Streak",
                                fontSize = 10.sp,
                                color = DuoGray,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${userStats.streak} Days",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isDark) DuoDarkText else DuoSlate
                            )
                        }
                    }
                }
                
                // Best Streak
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDark) DuoDarkSurface else DuoSoftGray
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .border(
                            width = 1.dp,
                            color = if (isDark) DuoDarkBorder else DuoLightGray,
                            shape = RoundedCornerShape(12.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "👑",
                            fontSize = 20.sp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = "Best Streak",
                                fontSize = 10.sp,
                                color = DuoGray,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${userStats.longestStreak} Days",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isDark) DuoDarkText else DuoSlate
                            )
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Heatmap Month labels row (Sun-Sat 15 columns)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                var lastMonthName = ""
                for (weekIndex in 0 until 15) {
                    val weekCal = startCalendar.clone() as Calendar
                    weekCal.add(Calendar.DAY_OF_YEAR, weekIndex * 7)
                    val mName = monthDf.format(weekCal.time)
                    val showLabel = mName != lastMonthName
                    if (showLabel) {
                        lastMonthName = mName
                    }
                    Box(
                        modifier = Modifier.width(14.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (showLabel) {
                            Text(
                                text = mName,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Black,
                                color = DuoGray,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
            
            // Grid itself (Days labels on left, followed by columns of 7 days)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Day of Week indicator column
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    val days = listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")
                    days.forEach { day ->
                        Text(
                            text = day,
                            fontSize = 8.sp,
                            color = DuoGray,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.height(14.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }
                
                // 15 columns representing past days
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    for (weekIndex in 0 until 15) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            for (dayIndex in 0 until 7) {
                                val cellIndex = weekIndex * 7 + dayIndex
                                val cellDateStr = heatmapCells[cellIndex]
                                
                                val cellCal = startCalendar.clone() as Calendar
                                cellCal.add(Calendar.DAY_OF_YEAR, cellIndex)
                                val isFuture = cellCal.after(Calendar.getInstance())
                                
                                val activity = activityMap[cellDateStr]
                                val score = if (activity != null) {
                                    activity.wordsLearned + activity.reviewsCompleted + activity.practiceSessions + activity.masteredCards
                                } else 0
                                
                                val isSelected = selectedDateStr == cellDateStr
                                
                                // Color assignment logic based on activity intensity
                                val cellColor = when {
                                    isFuture -> Color.Transparent
                                    score == 0 -> if (isDark) DuoDarkBorder.copy(alpha = 0.5f) else DuoLightGray.copy(alpha = 0.5f)
                                    score in 1..4 -> if (isDark) Color(0xFF0F5132) else Color(0xFFD1FAE5)
                                    score in 5..14 -> if (isDark) Color(0xFF198754) else Color(0xFFA7F3D0)
                                    else -> DuoGreen // High activity
                                }
                                
                                Box(
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(cellColor)
                                        .border(
                                            width = if (isSelected) 1.5.dp else if (score == 0 && !isFuture) 0.5.dp else 0.dp,
                                            color = if (isSelected) (if (isDark) Color.White else DuoSlate) else if (isDark) DuoDarkBorder else DuoLightGray,
                                            shape = RoundedCornerShape(3.dp)
                                        )
                                        .clickable(enabled = !isFuture) {
                                            selectedDateStr = cellDateStr
                                        }
                                )
                            }
                        }
                    }
                }
            }
            
            // Legend
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Less", fontSize = 9.sp, color = DuoGray)
                Spacer(modifier = Modifier.width(4.dp))
                listOf(
                    if (isDark) DuoDarkBorder.copy(alpha = 0.5f) else DuoLightGray.copy(alpha = 0.5f),
                    if (isDark) Color(0xFF0F5132) else Color(0xFFD1FAE5),
                    if (isDark) Color(0xFF198754) else Color(0xFFA7F3D0),
                    DuoGreen
                ).forEach { legendColor ->
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(legendColor)
                            .border(width = 0.5.dp, color = if (isDark) DuoDarkBorder else DuoLightGray, shape = RoundedCornerShape(2.dp))
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                }
                Text("More", fontSize = 9.sp, color = DuoGray)
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Day Details Panel
            val selectedActivity = activityMap[selectedDateStr] ?: DailyActivityEntity(date = selectedDateStr)
            val selectedCal = remember(selectedDateStr) {
                val cal = Calendar.getInstance()
                try {
                    val d = kDf.parse(selectedDateStr)
                    if (d != null) cal.time = d
                } catch (e: Exception) {}
                cal
            }
            val formattedSelectedDate = displayDf.format(selectedCal.time)
            
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isDark) DuoDarkSurface else DuoSoftGray
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = if (isDark) DuoDarkBorder else DuoLightGray,
                        shape = RoundedCornerShape(12.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp)
                ) {
                    Text(
                        text = if (selectedDateStr == todayStr) "⚡ TODAY'S ACTIVITY" else "📅 ACTIVITY RECORD",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = DuoGreen,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = formattedSelectedDate,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = if (isDark) DuoDarkText else DuoSlate,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    
                    HorizontalDivider(color = if (isDark) DuoDarkBorder else DuoLightGray, thickness = 1.dp, modifier = Modifier.padding(bottom = 10.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ActivityMetricsPill(label = "Words Learned", count = selectedActivity.wordsLearned, color = DuoBlue, modifier = Modifier.weight(1f))
                        ActivityMetricsPill(label = "Reviews Done", count = selectedActivity.reviewsCompleted, color = DuoOrange, modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ActivityMetricsPill(label = "Mastered Info", count = selectedActivity.masteredCards, color = DuoYellow, modifier = Modifier.weight(1f))
                        ActivityMetricsPill(label = "Practice Sets", count = selectedActivity.practiceSessions, color = DuoGreen, modifier = Modifier.weight(1f))
                    }
                    
                    // Daily Goal Progress Tracker inside details block
                    val goalPercent = if (userStats.dailyGoal > 0) {
                        (selectedActivity.wordsLearned.toFloat() / userStats.dailyGoal.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Daily Goal Progress",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = DuoGray
                        )
                        Text(
                            text = "${selectedActivity.wordsLearned} / ${userStats.dailyGoal} Words",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = if (selectedActivity.wordsLearned >= userStats.dailyGoal) DuoGreen else DuoGray
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (isDark) DuoDarkBorder else DuoLightGray)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(goalPercent)
                                .clip(RoundedCornerShape(5.dp))
                                .background(DuoGreen)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ActivityMetricsPill(
    label: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    val isDark = LocalThemeIsDark.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.15f))
            .border(width = 1.dp, color = color.copy(alpha = 0.3f), shape = RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column {
            Text(
                text = "$count",
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                color = if (isDark) DuoDarkText else DuoSlate
            )
            Text(
                text = label,
                fontSize = 9.sp,
                color = DuoGray,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
