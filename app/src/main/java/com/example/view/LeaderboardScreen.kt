package com.example.view

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.ui.theme.LocalThemeIsDark
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LeaderboardScreen(
    viewModel: GermanLingoViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = LocalThemeIsDark.current
    
    // States from viewmodel
    val firebaseUser by viewModel.firebaseUser.collectAsState()
    val isUserLoggedIn = firebaseUser != null
    val userProfile by viewModel.userProfile.collectAsState()
    val leaderboardList by viewModel.leaderboardList.collectAsState()
    val leaderboardLoading by viewModel.leaderboardLoading.collectAsState()
    val errorMsg by viewModel.leaderboardErrorMessage.collectAsState()
    val activeDaysLocal = viewModel.calculateActiveLearningDaysLocal()
    val stats by viewModel.userStats.collectAsState()
    
    // Color schemes based on dark/light status
    val backgroundColor = if (isDark) DuoDarkBg else DuoNaturalBg
    val cardBgColor = if (isDark) DuoDarkCard else DuoSoftGray
    val borderColor = if (isDark) DuoDarkBorder else DuoLightGray
    val primaryText = if (isDark) DuoDarkText else DuoSlate
    val secondaryText = DuoGray
    
    // Setup form input states
    var fullNameVal by remember { mutableStateOf("") }
    var usernameVal by remember { mutableStateOf("") }
    var countryVal by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }

    // Pre-fill fields if user updates their profile or profile exist
    LaunchedEffect(userProfile) {
        userProfile?.let {
            fullNameVal = it.fullName
            usernameVal = it.username
            countryVal = it.country
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor),
        topBar = {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(cardBgColor)
                        .border(width = 1.dp, color = borderColor.copy(alpha = 0.5f))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { viewModel.setScreen("home") },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (isDark) DuoDarkSurface else DuoSoftGray)
                            .border(width = 1.dp, color = borderColor, shape = CircleShape)
                            .testTag("leaderboard_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = primaryText
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Consistency Board",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            color = primaryText
                        )
                        Text(
                            text = "Global learning days leaderboard",
                            fontSize = 11.sp,
                            color = secondaryText
                        )
                    }

                    IconButton(
                        onClick = { viewModel.refreshLeaderboard() },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (isDark) DuoDarkSurface else DuoSoftGray)
                            .border(width = 1.dp, color = borderColor, shape = CircleShape)
                            .testTag("leaderboard_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh",
                            tint = DuoBlue
                        )
                    }
                }
                
                // Status Bar / Network indicator
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DuoBlueLight.copy(alpha = if (isDark) 0.15f else 0.7f))
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudQueue,
                        contentDescription = "Offline Sync Info",
                        tint = DuoBlueDark,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Real-time updates. Offline activities sync instantly when online.",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) DuoBlue else DuoBlueDark
                    )
                }
            }
        }
    ) { innerPadding ->
        val isGuest = firebaseUser == null || viewModel.firebaseService.isUserAnonymous
        
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(backgroundColor)
        ) {
            if (isGuest) {
                // Real-time Global Leaderboard Layout for Guest
                Column(modifier = Modifier.fillMaxSize()) {
                    
                    // Guest Call-to-action Neon Card
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .border(width = 1.dp, color = DuoOrange.copy(alpha = 0.5f), shape = RoundedCornerShape(14.dp)),
                        colors = CardDefaults.cardColors(containerColor = DuoOrangeLight.copy(alpha = if (isDark) 0.08f else 0.8f)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "",
                                    tint = DuoOrange,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Login or Register to join the global leaderboard",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp,
                                    color = if (isDark) DuoOrange else DuoOrangeDark
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Track your daily active learning days, upload your rank, and qualify to list on the global leaderboard. Use the 'Import / Export' menu or sign in via the drawer anytime to join!",
                                fontSize = 11.sp,
                                color = secondaryText,
                                textAlign = TextAlign.Center,
                                lineHeight = 16.sp
                            )
                        }
                    }

                    // Leaderboard lists
                    Box(modifier = Modifier.weight(1f)) {
                        if (leaderboardLoading && leaderboardList.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = DuoBlue)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text("Fetching live rankings...", color = DuoGray, fontSize = 12.sp)
                                }
                            }
                        } else if (errorMsg != null && leaderboardList.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.CloudOff, contentDescription = "Offline Mode", tint = DuoGray, modifier = Modifier.size(48.dp))
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Online leaderboard is temporarily unavailable or waiting connection.",
                                        color = DuoGray,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Button(
                                        onClick = { viewModel.refreshLeaderboard() },
                                        colors = ButtonDefaults.buttonColors(containerColor = DuoBlue),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Retry Loading", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 80.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "RANK",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 9.sp,
                                            color = DuoGray,
                                            modifier = Modifier.width(42.dp),
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = "LEARNER PROFILE",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 9.sp,
                                            color = DuoGray,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "ACTIVE DAYS",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 9.sp,
                                            color = DuoGray,
                                            modifier = Modifier.width(80.dp),
                                            textAlign = TextAlign.End
                                        )
                                    }
                                }

                                itemsIndexed(
                                    items = leaderboardList,
                                    key = { _, item -> item.uid },
                                    contentType = { _, _ -> "leaderboard_row" }
                                ) { index, item ->
                                    val rank = index + 1
                                    
                                    val itemBorderColor = when {
                                        rank == 1 -> DuoYellow.copy(alpha = 0.6f)
                                        rank == 2 -> Color(0xFFC0C0C0).copy(alpha = 0.5f) // Silver
                                        rank == 3 -> Color(0xFFCD7F32).copy(alpha = 0.5f) // Bronze
                                        else -> borderColor.copy(alpha = 0.3f)
                                    }

                                    val itemBgColor = cardBgColor

                                    Card(
                                        modifier = Modifier
                                            .animateItemAppearance(key = "leaderboard_${item.uid}")
                                            .fillMaxWidth()
                                            .border(width = 1.dp, color = itemBorderColor, shape = RoundedCornerShape(12.dp))
                                            .testTag("leaderboard_item_${rank}"),
                                        colors = CardDefaults.cardColors(containerColor = itemBgColor),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Rank Badge Custom UI
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        color = when (rank) {
                                                            1 -> DuoYellow
                                                            2 -> Color(0xFFE2E8F0)
                                                            3 -> Color(0xFFFFEDD5)
                                                            else -> Color.Transparent
                                                        },
                                                        shape = CircleShape
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = when (rank) {
                                                        1 -> "🥇"
                                                        2 -> "🥈"
                                                        3 -> "🥉"
                                                        else -> "$rank"
                                                    },
                                                    fontSize = if (rank <= 3) 15.sp else 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (rank <= 3) Color.Unspecified else secondaryText
                                                )
                                            }

                                            Spacer(modifier = Modifier.width(12.dp))

                                            // Flag & Name elements
                                            Text(
                                                text = item.countryFlag.ifEmpty { "🌐" },
                                                fontSize = 20.sp,
                                                modifier = Modifier.padding(end = 8.dp)
                                            )

                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = item.fullName,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 14.sp,
                                                        color = primaryText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                }
                                                Text(
                                                    text = "U: ${item.username}",
                                                    fontSize = 11.sp,
                                                    color = secondaryText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            Spacer(modifier = Modifier.width(8.dp))

                                            // Score Active Days display
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.End,
                                                modifier = Modifier.width(80.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CalendarToday,
                                                    contentDescription = null,
                                                    tint = DuoGreen,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "${item.activeLearningDays}",
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = primaryText
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // If logged in, check if profile exists
                val prof = userProfile
                if (prof == null) {
                    // Show Create Profile Setup Form
                    var formErrorText by remember { mutableStateOf<String?>(null) }
                    
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .background(DuoBlue.copy(alpha = 0.15f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PersonAdd,
                                contentDescription = "Add user profile icon",
                                tint = DuoBlue,
                                modifier = Modifier.size(36.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "Submit Your Details",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            color = primaryText,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = "Join the global rankings! Create your unique, case-insensitive username to publish your learning consistency statistics offline & online.",
                            fontSize = 13.sp,
                            color = secondaryText,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        Card(
                            colors = CardDefaults.cardColors(containerColor = cardBgColor),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(width = 1.dp, color = borderColor, shape = RoundedCornerShape(24.dp))
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                // Full Name field
                                Text(
                                    text = "FULL NAME (displays on leaderboard)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DuoGray,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                                OutlinedTextField(
                                    value = fullNameVal,
                                    onValueChange = { fullNameVal = it },
                                    placeholder = { Text("e.g. Md Najmul Haque", color = DuoGray) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("setup_full_name_field"),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = DuoBlue,
                                        unfocusedBorderColor = borderColor
                                    )
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                // Username field
                                Text(
                                    text = "USERNAME (must be globally unique)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DuoGray,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                                OutlinedTextField(
                                    value = usernameVal,
                                    onValueChange = { usernameVal = it.filter { char -> char.isLetterOrDigit() || char == '_' } },
                                    placeholder = { Text("e.g. Najmul", color = DuoGray) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("setup_username_field"),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = DuoBlue,
                                        unfocusedBorderColor = borderColor
                                    )
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                // Country field
                                Text(
                                    text = "COUNTRY NAME",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DuoGray,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = countryVal,
                                        onValueChange = { countryVal = it },
                                        placeholder = { Text("e.g. Bangladesh or BD", color = DuoGray) },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("setup_country_field"),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = DuoBlue,
                                            unfocusedBorderColor = borderColor
                                        )
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .background(if (isDark) DuoDarkSurface else DuoSoftGray, shape = RoundedCornerShape(10.dp))
                                            .border(width = 1.dp, color = borderColor, shape = RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val currentFlag = viewModel.getFlagEmoji(countryVal)
                                        Text(
                                            text = currentFlag,
                                            fontSize = 28.sp,
                                            modifier = Modifier.testTag("detected_country_flag")
                                        )
                                    }
                                }
                            }
                        }

                        if (formErrorText != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Card(
                                colors = CardDefaults.cardColors(containerColor = DuoRedLight.copy(alpha = if (isDark) 0.15f else 0.8f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(width = 1.dp, color = DuoRed, shape = RoundedCornerShape(10.dp)),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.ErrorOutline, contentDescription = "Error", tint = DuoRed)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = formErrorText ?: "",
                                        color = if (isDark) Color(0xFFFFA5A5) else DuoRedDark,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Button(
                            onClick = {
                                formErrorText = null
                                if (fullNameVal.trim().isEmpty()) {
                                    formErrorText = "Full Name cannot be empty."
                                    return@Button
                                }
                                if (usernameVal.trim().length < 3) {
                                    formErrorText = "Username must be at least 3 alphanumeric characters."
                                    return@Button
                                }
                                if (countryVal.trim().isEmpty()) {
                                    formErrorText = "Please enter your country."
                                    return@Button
                                }
                                
                                isSubmitting = true
                                viewModel.createOrUpdateProfile(
                                    fullName = fullNameVal.trim(),
                                    username = usernameVal.trim(),
                                    country = countryVal.trim(),
                                    onSuccess = {
                                        isSubmitting = false
                                        Toast.makeText(context, "Successfully joined the global Consistency Board!", Toast.LENGTH_LONG).show()
                                    },
                                    onError = { err ->
                                        isSubmitting = false
                                        formErrorText = err
                                    }
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DuoGreen),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("save_profile_button"),
                            enabled = !isSubmitting
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                            } else {
                                Icon(Icons.Default.Check, contentDescription = "Check Icon")
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Create & Join Leaderboard", fontWeight = FontWeight.Black, fontSize = 15.sp)
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(30.dp))
                    }
                } else {
                    // Authenticated & Profile Registered!
                    Column(modifier = Modifier.fillMaxSize()) {
                        
                        // User's own consistency stats summary at the top
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .border(width = 1.dp, color = DuoGreen.copy(alpha = 0.5f), shape = RoundedCornerShape(14.dp)),
                            colors = CardDefaults.cardColors(containerColor = DuoGreenLight.copy(alpha = if (isDark) 0.08f else 0.8f)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .background(DuoGreen, shape = CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = prof.countryFlag.ifEmpty { "🌐" },
                                        fontSize = 24.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = prof.fullName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = primaryText
                                    )
                                    Text(
                                        text = "U: ${prof.username} • ${prof.country}",
                                        fontSize = 11.sp,
                                        color = secondaryText
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "$activeDaysLocal",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Black,
                                        color = DuoGreen
                                    )
                                    Text(
                                        text = "Active Days",
                                        fontSize = 9.sp,
                                        color = secondaryText,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Leaderboard lists
                        Box(modifier = Modifier.weight(1f)) {
                            if (leaderboardLoading && leaderboardList.isEmpty()) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(color = DuoBlue)
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text("Fetching live rankings...", color = DuoGray, fontSize = 12.sp)
                                    }
                                }
                            } else if (errorMsg != null && leaderboardList.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Default.CloudOff, contentDescription = "Offline Mode", tint = DuoGray, modifier = Modifier.size(48.dp))
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = "Online leaderboard is temporarily unavailable or waiting connection.",
                                            color = DuoGray,
                                            fontSize = 13.sp,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Button(
                                            onClick = { viewModel.refreshLeaderboard() },
                                            colors = ButtonDefaults.buttonColors(containerColor = DuoBlue),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text("Retry Loading", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 80.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    item {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "RANK",
                                                fontWeight = FontWeight.Black,
                                                fontSize = 9.sp,
                                                color = DuoGray,
                                                modifier = Modifier.width(42.dp),
                                                textAlign = TextAlign.Center
                                            )
                                            Text(
                                                text = "LEARNER PROFILE",
                                                fontWeight = FontWeight.Black,
                                                fontSize = 9.sp,
                                                color = DuoGray,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "ACTIVE DAYS",
                                                fontWeight = FontWeight.Black,
                                                fontSize = 9.sp,
                                                color = DuoGray,
                                                modifier = Modifier.width(80.dp),
                                                textAlign = TextAlign.End
                                            )
                                        }
                                    }

                                    itemsIndexed(
                                        items = leaderboardList,
                                        key = { _, item -> item.uid },
                                        contentType = { _, _ -> "leaderboard_row" }
                                    ) { index, item ->
                                        val rank = index + 1
                                        val isMe = item.uid == firebaseUser?.uid
                                        
                                        val itemBorderColor = when {
                                            isMe -> DuoGreen.copy(alpha = 0.8f)
                                            rank == 1 -> DuoYellow.copy(alpha = 0.6f)
                                            rank == 2 -> Color(0xFFC0C0C0).copy(alpha = 0.5f) // Silver
                                            rank == 3 -> Color(0xFFCD7F32).copy(alpha = 0.5f) // Bronze
                                            else -> borderColor.copy(alpha = 0.3f)
                                        }

                                        val itemBgColor = when {
                                            isMe -> DuoGreenLight.copy(alpha = if (isDark) 0.05f else 0.4f)
                                            else -> cardBgColor
                                        }

                                        Card(
                                            modifier = Modifier
                                                .animateItemAppearance(key = "leaderboard_real_${item.uid}")
                                                .fillMaxWidth()
                                                .border(width = if (isMe) 2.dp else 1.dp, color = itemBorderColor, shape = RoundedCornerShape(12.dp))
                                                .testTag("leaderboard_item_${rank}"),
                                            colors = CardDefaults.cardColors(containerColor = itemBgColor),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                // Rank Badge Custom UI
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            color = when (rank) {
                                                                1 -> DuoYellow
                                                                2 -> Color(0xFFE2E8F0)
                                                                3 -> Color(0xFFFFEDD5)
                                                                else -> Color.Transparent
                                                            },
                                                            shape = CircleShape
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = when (rank) {
                                                            1 -> "🥇"
                                                            2 -> "🥈"
                                                            3 -> "🥉"
                                                            else -> "$rank"
                                                        },
                                                        fontSize = if (rank <= 3) 15.sp else 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (rank <= 3) Color.Unspecified else secondaryText
                                                    )
                                                }

                                                Spacer(modifier = Modifier.width(12.dp))

                                                // Flag & Name elements
                                                Text(
                                                    text = item.countryFlag.ifEmpty { "🌐" },
                                                    fontSize = 20.sp,
                                                    modifier = Modifier.padding(end = 8.dp)
                                                )

                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(
                                                            text = item.fullName,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 14.sp,
                                                            color = primaryText,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f, fill = false)
                                                        )
                                                        if (isMe) {
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Box(
                                                                modifier = Modifier
                                                                    .background(DuoGreen, shape = RoundedCornerShape(4.dp))
                                                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                                                            ) {
                                                                Text(
                                                                    text = "YOU",
                                                                    color = Color.White,
                                                                    fontSize = 8.sp,
                                                                    fontWeight = FontWeight.Bold
                                                                )
                                                            }
                                                        }
                                                    }
                                                    Text(
                                                        text = "U: ${item.username}",
                                                        fontSize = 11.sp,
                                                        color = secondaryText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }

                                                Spacer(modifier = Modifier.width(8.dp))

                                                // Score Active Days display
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.End,
                                                    modifier = Modifier.width(80.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.CalendarToday,
                                                        contentDescription = null,
                                                        tint = DuoGreen,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "${item.activeLearningDays}",
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.Black,
                                                        color = primaryText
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
        }
    }
}
