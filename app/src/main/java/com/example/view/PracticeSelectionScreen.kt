package com.example.view

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel

@Composable
fun PracticeSelectionScreen(
    viewModel: GermanLingoViewModel,
    modifier: Modifier = Modifier
) {
    val allVocab by viewModel.allVocabulary.collectAsState()
    val allThemas by viewModel.allThemas.collectAsState()
    val allVocabThemaLinks by viewModel.allVocabThemaLinks.collectAsState()
    val isDark = LocalThemeIsDark.current

    var showSmartFolderBrowser by remember { mutableStateOf(false) }

    val archivedWords = remember(allVocab) {
        allVocab.filter { it.isArchived && !it.isDeleted }
    }
    val nounCount = remember(archivedWords) {
        archivedWords.count { it.partOfSpeech.equals("Noun", ignoreCase = true) }
    }
    val verbCount = remember(archivedWords) {
        archivedWords.count { it.partOfSpeech.equals("Verb", ignoreCase = true) }
    }
    val adjCount = remember(archivedWords) {
        archivedWords.count { it.partOfSpeech.equals("Adjective", ignoreCase = true) }
    }
    val othersCount = remember(archivedWords) {
        archivedWords.count {
            !it.partOfSpeech.equals("Noun", ignoreCase = true) &&
                !it.partOfSpeech.equals("Verb", ignoreCase = true) &&
                !it.partOfSpeech.equals("Adjective", ignoreCase = true)
        }
    }
    val availableLevelFolders = remember(allVocab) {
        SmartFolderEngine.buildLevelFolders(allVocab)
    }

    val activeThemaCount = remember(allThemas, allVocab, allVocabThemaLinks) {
        val activeVocabIds = allVocab.filter { !it.isDeleted }.map { it.id }.toSet()
        allThemas.count { thema ->
            !thema.isDeleted && (
                allVocabThemaLinks.any { link ->
                    link.themaId == thema.themaId &&
                        link.cefrLevel.equals(thema.cefrLevel, ignoreCase = true) &&
                        link.vocabId in activeVocabIds
                } ||
                    allVocab.any { v ->
                        !v.isDeleted &&
                            v.themaId == thema.themaId &&
                            v.cefrLevel.equals(thema.cefrLevel, ignoreCase = true)
                    }
                )
        }
    }

    AnimatedContent(
        targetState = showSmartFolderBrowser,
        transitionSpec = {
            fadeIn(tween(180)) togetherWith fadeOut(tween(140))
        },
        label = "PracticeHubOrFolderBrowser",
        modifier = modifier.fillMaxSize()
    ) { isBrowsingFolders ->
        if (isBrowsingFolders) {
            SmartCustomPracticeBrowser(
                allVocab = allVocab,
                isDark = isDark,
                onCloseBrowser = { showSmartFolderBrowser = false },
                onStartPractice = { level, category, setNumber, rangeText ->
                    viewModel.setupCustomPracticeFilter(
                        level = level,
                        category = category,
                        setNumber = setNumber,
                        rangeText = rangeText
                    )
                }
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 600.dp)
                        .testTag("practice_hub_list"),
                    contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Compact Page Header
                    item(key = "header") {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Practice",
                                fontWeight = FontWeight.Black,
                                fontSize = 22.sp,
                                color = if (isDark) Color.White else DuoSlate
                            )
                            Text(
                                text = "Browse learned folders or jump into focused recall",
                                fontSize = 12.sp,
                                color = DuoGray
                            )
                        }
                    }

                    // Primary Entry Card: Smart Custom Practice (Folder-Based)
                    item(key = "smart_custom_entry") {
                        val heroBrush = Brush.linearGradient(
                            colors = if (isDark) {
                                listOf(DuoGreen.copy(alpha = 0.16f), DuoDarkCard)
                            } else {
                                listOf(DuoGreen.copy(alpha = 0.11f), DuoSoftGray)
                            }
                        )
                        Surface(
                            color = Color.Transparent,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.5.dp, DuoGreen.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(heroBrush)
                                .clickable { showSmartFolderBrowser = true }
                                .testTag("smart_custom_practice_entry_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .background(DuoGreen.copy(alpha = 0.18f), RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FolderOpen,
                                            contentDescription = "Smart Custom Practice folders",
                                            tint = DuoGreen,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "Smart Custom Practice",
                                                fontWeight = FontWeight.Black,
                                                fontSize = 16.sp,
                                                color = if (isDark) Color.White else DuoSlate,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "Choose a vocabulary folder and practice your selected words.",
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            color = DuoGray
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = if (isDark) DuoDarkSurface else Color.White.copy(alpha = 0.85f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        val folderMeta = if (availableLevelFolders.isEmpty()) {
                                            "No folders yet"
                                        } else {
                                            "${archivedWords.size} learned • ${availableLevelFolders.size} ${if (availableLevelFolders.size == 1) "level" else "levels"}"
                                        }
                                        Text(
                                            text = folderMeta,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDark) DuoDarkText else DuoSlate,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Button(
                                    onClick = { showSmartFolderBrowser = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = DuoGreen),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("smart_custom_browse_btn")
                                ) {
                                    Text(
                                        text = "Browse Vocabulary",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 14.sp,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "Browse Vocabulary",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Topic Practice Compact Entry Row
                    item(key = "topic_practice") {
                        val themaSummary = if (activeThemaCount == 1) {
                            "1 active Thema ready"
                        } else {
                            "$activeThemaCount active Themen ready"
                        }
                        CompactPracticeRowCard(
                            title = "Topic Practice",
                            subtitle = themaSummary,
                            icon = Icons.Default.ViewModule,
                            accent = DuoGreen,
                            isDark = isDark,
                            onClick = {
                                viewModel.clearCustomPracticeFilters()
                                viewModel.setScreen("topic_practice")
                            },
                            modifier = Modifier.testTag("topic_practice_selector_card")
                        )
                    }

                    // Category Recall Section Label
                    item(key = "modes_label") {
                        Text(
                            text = "CATEGORY RECALL",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = DuoGray,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.padding(top = 4.dp, start = 2.dp)
                        )
                    }

                    // Responsive 2-Column / Narrow Fallback Category Grid
                    item(key = "category_grid") {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val useTwoColumns = maxWidth >= 312.dp
                            if (useTwoColumns) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CompactCategoryTile(
                                            title = "Nouns",
                                            count = nounCount,
                                            icon = Icons.Default.Book,
                                            accent = DuoBlue,
                                            isDark = isDark,
                                            onClick = {
                                                viewModel.clearCustomPracticeFilters()
                                                viewModel.setScreen("practice_nouns")
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("practice_nouns_selector_card")
                                        )
                                        CompactCategoryTile(
                                            title = "Verbs",
                                            count = verbCount,
                                            icon = Icons.Default.DirectionsRun,
                                            accent = DuoOrange,
                                            isDark = isDark,
                                            onClick = {
                                                viewModel.clearCustomPracticeFilters()
                                                viewModel.setScreen("practice_verbs")
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("practice_verbs_selector_card")
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CompactCategoryTile(
                                            title = "Adjectives",
                                            count = adjCount,
                                            icon = Icons.Default.Palette,
                                            accent = DuoYellowDark,
                                            isDark = isDark,
                                            onClick = {
                                                viewModel.clearCustomPracticeFilters()
                                                viewModel.setScreen("practice_adjectives")
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("practice_adjectives_selector_card")
                                        )
                                        CompactCategoryTile(
                                            title = "Others",
                                            count = othersCount,
                                            icon = Icons.Default.Category,
                                            accent = DuoRed,
                                            isDark = isDark,
                                            onClick = {
                                                viewModel.clearCustomPracticeFilters()
                                                viewModel.setScreen("practice_others")
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("practice_others_selector_card")
                                        )
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CompactPracticeRowCard(
                                        title = "Nouns",
                                        subtitle = "$nounCount learned cards",
                                        icon = Icons.Default.Book,
                                        accent = DuoBlue,
                                        isDark = isDark,
                                        onClick = {
                                            viewModel.clearCustomPracticeFilters()
                                            viewModel.setScreen("practice_nouns")
                                        },
                                        modifier = Modifier.testTag("practice_nouns_selector_card")
                                    )
                                    CompactPracticeRowCard(
                                        title = "Verbs",
                                        subtitle = "$verbCount learned cards",
                                        icon = Icons.Default.DirectionsRun,
                                        accent = DuoOrange,
                                        isDark = isDark,
                                        onClick = {
                                            viewModel.clearCustomPracticeFilters()
                                            viewModel.setScreen("practice_verbs")
                                        },
                                        modifier = Modifier.testTag("practice_verbs_selector_card")
                                    )
                                    CompactPracticeRowCard(
                                        title = "Adjectives",
                                        subtitle = "$adjCount learned cards",
                                        icon = Icons.Default.Palette,
                                        accent = DuoYellowDark,
                                        isDark = isDark,
                                        onClick = {
                                            viewModel.clearCustomPracticeFilters()
                                            viewModel.setScreen("practice_adjectives")
                                        },
                                        modifier = Modifier.testTag("practice_adjectives_selector_card")
                                    )
                                    CompactPracticeRowCard(
                                        title = "Others",
                                        subtitle = "$othersCount learned cards",
                                        icon = Icons.Default.Category,
                                        accent = DuoRed,
                                        isDark = isDark,
                                        onClick = {
                                            viewModel.clearCustomPracticeFilters()
                                            viewModel.setScreen("practice_others")
                                        },
                                        modifier = Modifier.testTag("practice_others_selector_card")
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
private fun CompactPracticeRowCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (isDark) DuoDarkCard else DuoSoftGray,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, if (isDark) DuoDarkBorder else DuoLightGray),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(accent.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                    color = if (isDark) Color.White else DuoSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = DuoGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Open $title",
                tint = DuoGray,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun CompactCategoryTile(
    title: String,
    count: Int,
    icon: ImageVector,
    accent: Color,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (isDark) DuoDarkCard else DuoSoftGray,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, if (isDark) DuoDarkBorder else DuoLightGray),
        modifier = modifier
            .heightIn(min = 84.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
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
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(accent.copy(alpha = 0.14f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = DuoGray,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                    color = if (isDark) Color.White else DuoSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$count ${if (count == 1) "card" else "cards"}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DuoGray
                )
            }
        }
    }
}
