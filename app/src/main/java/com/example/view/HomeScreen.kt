package com.example.view

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import com.example.ui.theme.LocalThemeIsDark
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun HomeScreen(
    viewModel: GermanLingoViewModel,
    modifier: Modifier = Modifier
) {
    val userStats by viewModel.userStats.collectAsState()
    val allVocab by viewModel.allVocabulary.collectAsState()
    val selectedLevel by viewModel.selectedLevel.collectAsState()
    val isDark = LocalThemeIsDark.current

    val levelCategories = listOf("ALL", "A1", "A2", "B1", "B2", "C1")

    // Dynamic calculations for lesson progress
    val now = System.currentTimeMillis()
    val dueWordsCount = allVocab.count { it.isLearned && !it.isArchived && it.nextReviewTimestamp <= now }
    val unlearnedForLevel = allVocab.filter { (selectedLevel == "ALL" || it.cefrLevel == selectedLevel) && !it.isLearned && !it.isArchived }
    val countUnlearned = unlearnedForLevel.size

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 42.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Welcome Header & Green XP card side-by-side
        item {
            AnimateEntry {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Column: Greetings
                    Column(modifier = Modifier.weight(1.1f)) {
                        Text(
                            text = "Guten Tag! 👋",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isDark) Color.White else DuoSlate,
                            letterSpacing = (-0.5).sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Let's reach today's goals! 🇩🇪",
                            fontSize = 13.sp,
                            color = if (isDark) Color(0xFF94A3B8) else DuoGray,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    // Right Column: Green XP Card
                    Card(
                        modifier = Modifier
                            .weight(0.9f)
                            .clip(RoundedCornerShape(24.dp))
                            .shadow(elevation = 8.dp, shape = RoundedCornerShape(24.dp)),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                    ) {
                        Box(
                            modifier = Modifier
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0xFF23B574), Color(0xFF107343))
                                    )
                                )
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                        ) {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("⭐", fontSize = 16.sp)
                                    Text(
                                        text = "${userStats.xp} XP",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Total Experience",
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        // CEFR Pill Chip Selection row (ALL active, A1, A2, etc)
        item {
            AnimateEntry {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    levelCategories.forEach { lvl ->
                        val isSelected = selectedLevel == lvl
                        val animatedBgColor by animateColorAsState(
                            targetValue = if (isSelected) DuoGreen else (if (isDark) Color(0xFF151C33) else DuoSoftGray),
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                            label = "ChipBg_$lvl"
                        )
                        val animatedBorderColor by animateColorAsState(
                            targetValue = if (isSelected) DuoGreen else (if (isDark) Color(0xFF22365A) else Color(0x1F000000)),
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                            label = "ChipBorder_$lvl"
                        )
                        val animatedTextColor by animateColorAsState(
                            targetValue = if (isSelected) Color.White else (if (isDark) Color(0xFF94A3B8) else DuoGray),
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                            label = "ChipText_$lvl"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(animatedBgColor)
                                .border(
                                    width = 1.5.dp,
                                    color = animatedBorderColor,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .pressScaleEffect()
                                .clickable {
                                    viewModel.setLevel(lvl)
                                }
                                .testTag("level_chip_$lvl"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = lvl,
                                fontWeight = FontWeight.Black,
                                color = animatedTextColor,
                                fontSize = 12.sp,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }
                }
            }
        }

        // Feature Card 1: Daily Word Goal (Blue / Soft Sky Blue Card)
        item {
            AnimateEntry {
                Card(
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(elevation = 6.dp, shape = RoundedCornerShape(28.dp)),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isDark) {
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0xFF1C5CE5), Color(0xFF0C247A))
                                    )
                                } else {
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0xD9E0F2FE), Color(0xD9BAE6FD))
                                    )
                                }
                            )
                            .padding(20.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    // Lightning Icon Holder
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(if (isDark) Color(0xFF0C1938) else Color(0x220EA5E9)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Bolt,
                                            contentDescription = "Bolt Goal Icon",
                                            tint = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }

                                    Column {
                                        Text(
                                            text = "Daily Word Goal",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 16.sp,
                                            color = if (isDark) Color.White else Color(0xFF0369A1)
                                        )
                                        Text(
                                            text = "Learn more words to secure progress",
                                            fontSize = 12.sp,
                                            color = if (isDark) Color(0xFF93C5FD).copy(alpha = 0.85f) else Color(0xFF0284C7),
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Progress Counter directly above the progress bar, aligned right
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AnimatedCounterText(
                                    value = userStats.wordsLearnedToday,
                                    suffix = "/${userStats.dailyGoal}",
                                    fontWeight = FontWeight.Black,
                                    color = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7),
                                    style = LocalTextStyle.current.copy(
                                        fontSize = 15.sp,
                                        letterSpacing = 0.5.sp
                                    )
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Glowing progress bar line (Animated)
                            val progressPercentTarget = if (userStats.dailyGoal > 0) {
                                (userStats.wordsLearnedToday.toFloat() / userStats.dailyGoal.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            val progressPercent by animateFloatAsState(
                                targetValue = progressPercentTarget,
                                animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
                                label = "HomeDailyGoalProgress"
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(CircleShape)
                                    .background(if (isDark) Color(0xFF0C1635) else Color(0x33E0F2FE))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(progressPercent)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = if (isDark) {
                                                    listOf(Color(0xFF38BDF8), Color(0xFF0EA5E9))
                                                } else {
                                                    listOf(Color(0xFF0EA5E9), Color(0xFF0284C7))
                                                }
                                            )
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Feature Card 2: Quick Continue Lesson (Emerald / Soft Mint Green Card)
        item {
            AnimateEntry {
                Card(
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(elevation = 6.dp, shape = RoundedCornerShape(28.dp)),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isDark) {
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0xFF22C55E), Color(0xFF14532D))
                                    )
                                } else {
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0xD9DCFCE7), Color(0xD9A7F3D0))
                                    )
                                }
                            )
                            .padding(20.dp)
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                // Graduation Cap Icon Holder
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(if (isDark) Color(0xFF0C2413) else Color(0x33A7F3D0)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.School,
                                        contentDescription = "School Cap Icon",
                                        tint = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D),
                                        modifier = Modifier.size(24.dp)
                                    )
                                }

                                Column {
                                    Text(
                                        text = "Quick Continue Lesson",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 16.sp,
                                        color = if (isDark) Color.White else Color(0xFF166534)
                                    )
                                    Text(
                                        text = "$countUnlearned words waiting to be unlocked in $selectedLevel",
                                        fontSize = 12.sp,
                                        color = if (isDark) Color(0xFF86EFAC).copy(alpha = 0.85f) else Color(0xFF15803D),
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            // Large White / DuoGreen CTA Button
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (isDark) Color.White else DuoGreen)
                                    .pressScaleEffect()
                                    .clickable {
                                        val size = minOf(countUnlearned, userStats.dailyGoal)
                                        viewModel.startLearningSession(size)
                                    }
                                    .testTag("start_learn_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = if (isDark) Color(0xFF15803D) else Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "START $selectedLevel LESSON".uppercase(),
                                        fontWeight = FontWeight.Black,
                                        fontSize = 13.sp,
                                        color = if (isDark) Color(0xFF15803D) else Color.White,
                                        letterSpacing = 0.5.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Feature Card 3: Today's Due Reviews (Purple / Soft Lavender Card)
        item {
            AnimateEntry {
                Card(
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(elevation = 6.dp, shape = RoundedCornerShape(28.dp)),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isDark) {
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0xFF6F1CD6), Color(0xFF260559))
                                    )
                                } else {
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0xD9F3E8FF), Color(0xD9E9D5FF))
                                    )
                                }
                            )
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                // Clock Icon Holder
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(if (isDark) Color(0xFF1B0740) else Color(0x33E9D5FF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AccessTime,
                                        contentDescription = "Review Clock Icon",
                                        tint = if (isDark) Color(0xFFC084FC) else Color(0xFF6B21A8),
                                        modifier = Modifier.size(24.dp)
                                    )
                                }

                                Column {
                                    Text(
                                        text = "Today's Due Reviews",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 16.sp,
                                        color = if (isDark) Color.White else Color(0xFF6B21A8)
                                    )
                                    Text(
                                        text = if (dueWordsCount > 0) "$dueWordsCount words need spaced practice!" else "All caught up on vocabulary!",
                                        fontSize = 12.sp,
                                        color = if (isDark) Color(0xFFD8B4FE).copy(alpha = 0.85f) else Color(0xFF7E22CE),
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            // Revise Pill Button
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xFF9333EA))
                                    .pressScaleEffect()
                                    .clickable { viewModel.setScreen("revision") }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "REVISE",
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    letterSpacing = 0.5.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section header for Grammar Elements
        item {
            AnimateEntry {
                Text(
                    text = "Grammar & Sentence Training",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    color = if (isDark) Color.White else DuoSlate,
                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                )
            }
        }

        // 3-Column Grammar Categories Cards
        item {
            AnimateEntry {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Connectors
                    GrammarCategoryCard(
                        title = "German\nConnectors",
                        subtitle = "Nebensatz and clause connectors",
                        icon = Icons.Default.Link,
                        gradient = if (isDark) {
                            Brush.verticalGradient(colors = listOf(Color(0xFF14B8A6), Color(0xFF0F766E)))
                        } else {
                            Brush.verticalGradient(colors = listOf(Color(0xD9FFEDD5), Color(0xD9FED7AA)))
                        },
                        iconBgColor = if (isDark) Color(0xFF0F4E47) else Color(0x33FFEDD5),
                        iconColor = if (isDark) Color(0xFF2DD4BF) else Color(0xFFEA580C),
                        arrowBgColor = if (isDark) Color(0xFF14B8A6) else Color(0xFFEA580C),
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.setScreen("connectors") }
                    )

                    // Prepositions
                    GrammarCategoryCard(
                        title = "German\nPrepositions",
                        subtitle = "Akkusativ, Dativ & Direction rules",
                        icon = Icons.Default.SwapVert,
                        gradient = if (isDark) {
                            Brush.verticalGradient(colors = listOf(Color(0xFF3B82F6), Color(0xFF1D4ED8)))
                        } else {
                            Brush.verticalGradient(colors = listOf(Color(0xD9FEE2E2), Color(0xD9FCA5A5)))
                        },
                        iconBgColor = if (isDark) Color(0xFF172D7A) else Color(0x33FEE2E2),
                        iconColor = if (isDark) Color(0xFF60A5FA) else Color(0xFFDC2626),
                        arrowBgColor = if (isDark) Color(0xFF3B82F6) else Color(0xFFDC2626),
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.setScreen("prepositions") }
                    )

                    // Sentence Patterns
                    GrammarCategoryCard(
                        title = "Sentence\nPatterns",
                        subtitle = "Improve your sentence structure",
                        icon = Icons.Default.FormatQuote,
                        gradient = if (isDark) {
                            Brush.verticalGradient(colors = listOf(Color(0xFFEC6C4D), Color(0xFFB13D22)))
                        } else {
                            Brush.verticalGradient(colors = listOf(Color(0xD9FEF3C7), Color(0xD9FDE047)))
                        },
                        iconBgColor = if (isDark) Color(0xFF70200F) else Color(0x33FEF3C7),
                        iconColor = if (isDark) Color(0xFFFB923C) else Color(0xFFCA8A04),
                        arrowBgColor = if (isDark) Color(0xFFEC6C4D) else Color(0xFFCA8A04),
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.setScreen("sentence_patterns") }
                    )
                }
            }
        }
    }
}

// 3D/Flat Premium Grammar Category Card
@Composable
fun GrammarCategoryCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    gradient: Brush,
    iconBgColor: Color,
    iconColor: Color,
    arrowBgColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isDark = LocalThemeIsDark.current
    Card(
        shape = RoundedCornerShape(26.dp),
        modifier = modifier
            .height(260.dp)
            .clip(RoundedCornerShape(26.dp))
            .shadow(elevation = 6.dp, shape = RoundedCornerShape(26.dp))
            .cardPressScaleEffect()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(gradient)
                .padding(horizontal = 8.dp, vertical = 12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    // Circle ambient icon backing
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(iconBgColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = title,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        color = if (isDark) Color.White else DuoSlate,
                        lineHeight = 16.sp
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = subtitle,
                        fontSize = 10.sp,
                        color = if (isDark) Color.White.copy(alpha = 0.8f) else DuoGray,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Centered button inside right circle
                Box(
                    modifier = Modifier
                        .align(Alignment.End)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(arrowBgColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.NavigateNext,
                        contentDescription = "Navigate to subtopic",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

// Global Reusable 3D Duolingo Mechanical Press-Down Button
@Composable
fun DuoButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = DuoGreen,
    shadowColor: Color = DuoGreenDark,
    contentColor: Color = Color.White,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val verticalOffset by animateDpAsState(
        targetValue = if (isPressed && enabled) 4.dp else 0.dp,
        animationSpec = tween(durationMillis = 100, easing = FastOutSlowInEasing),
        label = "BtnOffset"
    )

    val shadowHeight = if (enabled) 5.dp else 2.dp

    Box(
        modifier = modifier
            .padding(bottom = shadowHeight)
            .graphicsLayer { translationY = verticalOffset.toPx() }
            .pressScaleEffect()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
    ) {
        // Shadow layer
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .matchParentSize()
                .offset(y = shadowHeight)
                .background(
                    color = if (enabled) shadowColor else DuoLightGray.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(20.dp)
                )
        )
        // Foreground surface panel
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .background(
                    color = if (enabled) backgroundColor else DuoLightGray,
                    shape = RoundedCornerShape(20.dp)
                ),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
    }
}

