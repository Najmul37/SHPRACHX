package com.example.view

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.example.ui.theme.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel

@Composable
fun ProfileScreen(
    viewModel: GermanLingoViewModel,
    modifier: Modifier = Modifier,
    onBackupStatusClick: () -> Unit = {}
) {
    val userStats by viewModel.userStats.collectAsState()
    val allVocab by viewModel.allVocabulary.collectAsState()
    val selectedAvatar by viewModel.profileAvatar.collectAsState()
    val isDark = LocalThemeIsDark.current

    val username = viewModel.getExistingUsername().ifEmpty { "Learner" }
    val country = viewModel.getExistingCountry().ifEmpty { "Global" }
    val memberSince = viewModel.getExistingMemberSince().ifEmpty { "Just Now" }

    val wordsLearned = allVocab.count { it.isLearned }
    val currentLevel = viewModel.calculateLanguageLevel(wordsLearned)
    val totalXp = userStats.xp
    val highestStreak = userStats.longestStreak

    val primaryText = if (isDark) DuoDarkText else DuoSlate
    val secondaryText = DuoGray
    val cardBgColor = if (isDark) DuoDarkCard else DuoSoftGray
    val borderColor = if (isDark) DuoDarkBorder else DuoLightGray

    val headerCardBg = if (isDark) DuoDarkCard else PaletteMintCloud
    val xpCardBg = if (isDark) DuoDarkCard else PaletteArylideYellow
    val currentLevelCardBg = if (isDark) DuoDarkCard else PaletteFoggyBlue
    val highestStreakCardBg = if (isDark) DuoDarkCard else PaletteVanillaCream
    val wordsLearnedCardBg = if (isDark) DuoDarkCard else PaletteLilacMist
    val memberSinceCardBg = if (isDark) DuoDarkCard else PaletteAstroBound
    val syncCardBg = if (isDark) DuoDarkCard else PaletteVanillaCream

    var showEditProfileDialog by remember { mutableStateOf(false) }

    // Edit Profile Dialog Implementation
    if (showEditProfileDialog) {
        var tempUsername by remember { mutableStateOf(username) }
        var tempCountry by remember { mutableStateOf(country) }
        var tempAvatar by remember { mutableStateOf(selectedAvatar) }

        AlertDialog(
            modifier = Modifier.dialogFadeScale(),
            onDismissRequest = { showEditProfileDialog = false },
            title = {
                Text(
                    text = "Edit Profile",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = primaryText
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Username input
                    OutlinedTextField(
                        value = tempUsername,
                        onValueChange = { tempUsername = it },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DuoGreen,
                            focusedLabelColor = DuoGreen,
                            cursorColor = DuoGreen
                        )
                    )

                    // Country input
                    OutlinedTextField(
                        value = tempCountry,
                        onValueChange = { tempCountry = it },
                        label = { Text("Country") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DuoGreen,
                            focusedLabelColor = DuoGreen,
                            cursorColor = DuoGreen
                        )
                    )

                    // Change Avatar section
                    Text(
                        text = "Change Avatar",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = DuoGray
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Male option card
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    width = 2.dp,
                                    color = if (tempAvatar == "male") DuoGreen else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                ),
                            colors = CardDefaults.cardColors(
                                containerColor = if (tempAvatar == "male") {
                                    if (isDark) DuoGreen.copy(alpha = 0.15f) else DuoGreen.copy(alpha = 0.08f)
                                } else cardBgColor
                            ),
                            shape = RoundedCornerShape(12.dp),
                            onClick = { tempAvatar = "male" }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(text = "👨", fontSize = 28.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Male",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (tempAvatar == "male") DuoGreen else primaryText
                                )
                            }
                        }

                        // Female option card
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    width = 2.dp,
                                    color = if (tempAvatar == "female") DuoGreen else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                ),
                            colors = CardDefaults.cardColors(
                                containerColor = if (tempAvatar == "female") {
                                    if (isDark) DuoGreen.copy(alpha = 0.15f) else DuoGreen.copy(alpha = 0.08f)
                                } else cardBgColor
                            ),
                            shape = RoundedCornerShape(12.dp),
                            onClick = { tempAvatar = "female" }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(text = "👩", fontSize = 28.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Female",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (tempAvatar == "female") DuoGreen else primaryText
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (tempUsername.trim().isNotEmpty()) {
                            viewModel.setProfileDetails(
                                username = tempUsername.trim(),
                                country = tempCountry.trim().ifEmpty { "Global" },
                                avatar = tempAvatar
                            )
                            showEditProfileDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DuoGreen)
                ) {
                    Text("Save", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showEditProfileDialog = false }
                ) {
                    Text("Cancel", color = DuoGray)
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 24.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. HEADER CARD (Avatar and Basic Info)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .border(width = 1.dp, color = borderColor, shape = RoundedCornerShape(20.dp)),
                colors = CardDefaults.cardColors(containerColor = headerCardBg),
                shape = RoundedCornerShape(20.dp),
                onClick = { showEditProfileDialog = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start
                ) {
                    // Profile Avatar with dynamic gradient
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(
                                brush = Brush.linearGradient(
                                    colors = listOf(DuoGreen, DuoBlue)
                                ),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (selectedAvatar == "male") "👨" else "👩",
                            fontSize = 32.sp,
                            modifier = Modifier.testTag("profile_avatar_emoji")
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = username,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText,
                            modifier = Modifier.testTag("profile_username_text")
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Public,
                                contentDescription = "Country Icon",
                                tint = DuoBlue,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = country,
                                fontSize = 13.sp,
                                color = secondaryText,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.testTag("profile_country_text")
                            )
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = "Tap to edit profile",
                            fontSize = 11.sp,
                            color = DuoGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    IconButton(
                        onClick = { showEditProfileDialog = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Profile",
                            tint = DuoGreen
                        )
                    }
                }
            }
        }

        // 2. STATISTICS GRID
        item {
            Text(
                text = "Your Progress Stats",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = primaryText,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, bottom = 4.dp)
            )
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Level & XP Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = "Current Level",
                        value = currentLevel,
                        icon = Icons.Default.TrendingUp,
                        iconColor = DuoGreen,
                        testTag = "profile_level_text",
                        modifier = Modifier.weight(1f),
                        cardBgColor = currentLevelCardBg,
                        borderColor = borderColor,
                        isDark = isDark
                    )

                    StatCard(
                        title = "Total XP",
                        value = "$totalXp XP",
                        icon = Icons.Default.Star,
                        iconColor = DuoYellow,
                        testTag = "profile_xp_text",
                        modifier = Modifier.weight(1f),
                        cardBgColor = xpCardBg,
                        borderColor = borderColor,
                        isDark = isDark
                    )
                }

                // Streak & Words Learned Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = "Highest Streak",
                        value = "$highestStreak Days",
                        icon = Icons.Default.LocalFireDepartment,
                        iconColor = DuoOrange,
                        testTag = "profile_streak_text",
                        modifier = Modifier.weight(1f),
                        cardBgColor = highestStreakCardBg,
                        borderColor = borderColor,
                        isDark = isDark
                    )

                    StatCard(
                        title = "Words Learned",
                        value = "$wordsLearned Words",
                        icon = Icons.Default.School,
                        iconColor = DuoBlue,
                        testTag = "profile_words_text",
                        modifier = Modifier.weight(1f),
                        cardBgColor = wordsLearnedCardBg,
                        borderColor = borderColor,
                        isDark = isDark
                    )
                }

                // Member Since Card (Full Width)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 1.dp, color = borderColor, shape = RoundedCornerShape(24.dp)),
                    colors = CardDefaults.cardColors(containerColor = memberSinceCardBg),
                    shape = RoundedCornerShape(24.dp)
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
                                .background(
                                    color = if (isDark) DuoDarkSurface else DuoOrangeLight,
                                    shape = RoundedCornerShape(8.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = "Calendar Icon",
                                tint = DuoOrange
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column {
                            Text(
                                text = "Member Since",
                                fontSize = 12.sp,
                                color = secondaryText,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = memberSince,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryText,
                                modifier = Modifier.testTag("profile_member_since_text")
                            )
                        }
                    }
                }
            }
        }

        // 3. CLOUD SYNC & BACKUP SECTION
        item {
            Text(
                text = "Cloud Backup & Sync",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = primaryText,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, bottom = 4.dp, top = 8.dp)
            )
        }

        item {
            val firebaseUser by viewModel.firebaseUser.collectAsState()
            val syncState by viewModel.syncState.collectAsState()
            
            // Get email / guest state
            val isGuest = firebaseUser == null || viewModel.firebaseService.isUserAnonymous
            val emailText = if (isGuest) "Guest Mode" else (firebaseUser?.email ?: "Guest Mode")
            
            // Backup status text and button text
            val backupStatusText = when {
                isGuest -> "Offline"
                syncState == "SYNCING" -> "Syncing..."
                syncState == "SUCCESS" -> "Connected & Active"
                else -> "Offline / Failed"
            }
            
            val backupIconEmoji = when {
                isGuest -> "🔴"
                syncState == "SYNCING" -> "🟡"
                syncState == "SUCCESS" -> "🟢"
                else -> "🔴"
            }

            // Get last sync timestamp from shared preferences
            val context = androidx.compose.ui.platform.LocalContext.current
            val prefs = remember { context.getSharedPreferences("GermanLingoPrefs", android.content.Context.MODE_PRIVATE) }
            val lastSyncTime = prefs.getString("last_sync_time_str", "Never") ?: "Never"

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 1.dp, color = borderColor, shape = RoundedCornerShape(24.dp)),
                colors = CardDefaults.cardColors(containerColor = syncCardBg),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Email row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(
                                    color = if (isDark) DuoDarkSurface else DuoBlue.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(8.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("📧", fontSize = 20.sp)
                        }
                        
                        Spacer(modifier = Modifier.width(16.dp))
                        
                        Column {
                            Text(
                                text = "Email",
                                fontSize = 12.sp,
                                color = secondaryText,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = emailText,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryText,
                                modifier = Modifier.testTag("profile_email_text")
                            )
                        }
                    }

                    HorizontalDivider(color = borderColor.copy(alpha = 0.5f))

                    // Backup Status Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(
                                        color = if (isDark) DuoDarkSurface else DuoGreen.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(8.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("☁️", fontSize = 20.sp)
                            }
                            
                            Spacer(modifier = Modifier.width(16.dp))
                            
                            Column {
                                Text(
                                    text = "Backup Status",
                                    fontSize = 12.sp,
                                    color = secondaryText,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = backupStatusText,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryText
                                )
                            }
                        }

                        // Button for backup status
                        Button(
                            onClick = onBackupStatusClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isDark) DuoDarkSurface else DuoSoftGray
                            ),
                            border = BorderStroke(1.dp, if (isDark) Color.DarkGray else Color.LightGray),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("profile_backup_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(text = backupIconEmoji, fontSize = 12.sp)
                                Text(
                                    text = backupStatusText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) Color.White else DuoSlate
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = borderColor.copy(alpha = 0.5f))

                    // Last Sync row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(
                                    color = if (isDark) DuoDarkSurface else DuoOrangeLight,
                                    shape = RoundedCornerShape(8.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("🕒", fontSize = 20.sp)
                        }
                        
                        Spacer(modifier = Modifier.width(16.dp))
                        
                        Column {
                            Text(
                                text = "Last Sync",
                                fontSize = 12.sp,
                                color = secondaryText,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = lastSyncTime,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryText,
                                modifier = Modifier.testTag("profile_last_sync_text")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    icon: ImageVector,
    iconColor: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    cardBgColor: Color,
    borderColor: Color,
    isDark: Boolean
) {
    Card(
        modifier = modifier
            .border(width = 1.dp, color = borderColor, shape = RoundedCornerShape(24.dp)),
        colors = CardDefaults.cardColors(containerColor = cardBgColor),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        color = if (isDark) DuoDarkSurface else iconColor.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = "$title Icon",
                    tint = iconColor,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = title,
                fontSize = 12.sp,
                color = DuoGray,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = value,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                color = if (isDark) DuoDarkText else DuoSlate,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}
