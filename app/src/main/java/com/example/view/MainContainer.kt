package com.example.view

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import com.example.ui.theme.LocalThemeIsDark
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import android.widget.Toast
import android.util.Log
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction

// Optimized zero-overhead tracker that avoids composition-phase mutations of State
class NavigationTracker(initialScreen: String) {
    var previousScreen = initialScreen
    val history = ArrayList<String>().apply { add(initialScreen) }
    var isForward = true

    fun track(currentScreen: String) {
        if (currentScreen != previousScreen) {
            val lastIndex = history.lastIndex
            if (lastIndex > 0 && history[lastIndex - 1] == currentScreen) {
                history.removeAt(lastIndex)
                isForward = false
            } else if (history.contains(currentScreen)) {
                val targetIndex = history.indexOf(currentScreen)
                while (history.size > targetIndex + 1) {
                    history.removeAt(history.size - 1)
                }
                isForward = false
            } else {
                history.add(currentScreen)
                isForward = true
            }
            previousScreen = currentScreen
        }
    }
}

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MainContainer(
    viewModel: GermanLingoViewModel,
    modifier: Modifier = Modifier
) {
    val currentScreen by viewModel.currentScreen.collectAsState()
    com.example.ui.theme.globalActiveScreen = currentScreen

    // Smooth, premium history-based navigation direction tracker
    val tracker = remember { NavigationTracker("home") }
    tracker.track(currentScreen)

    androidx.activity.compose.BackHandler(enabled = tracker.history.size > 1) {
        val prev = tracker.history[tracker.history.size - 2]
        viewModel.setScreen(prev)
    }

    val userStats by viewModel.userStats.collectAsState()
    val syncState by viewModel.syncState.collectAsState()
    val isDebugMode by viewModel.isDebugMode.collectAsState()
    val soundEffectsEnabled by viewModel.soundEffectsEnabled.collectAsState()
    val hapticFeedbackEnabled by viewModel.hapticFeedbackEnabled.collectAsState()
    val allVocab by viewModel.allVocabulary.collectAsState()
    val activeNoteId by viewModel.activeNoteId.collectAsState()
    val selectedAvatar by viewModel.profileAvatar.collectAsState()
    val isDark = LocalThemeIsDark.current

    val context = LocalContext.current

    // PHASE 8: Onboarding states
    val prefs = context.getSharedPreferences("deutsch_lingo_prefs", android.content.Context.MODE_PRIVATE)
    var onboardingCompleted by remember {
        mutableStateOf(
            prefs.getBoolean("onboarding_completed", false) || viewModel.getExistingUsername().isNotEmpty()
        )
    }
    val existingUsername = viewModel.getExistingUsername()
    val hasCompletedOnboarding = prefs.getBoolean("onboarding_completed", false)
    val showOnboarding = existingUsername.isEmpty() && !hasCompletedOnboarding && !onboardingCompleted
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    // Dialog state controllers
    var showImportDialog by remember { mutableStateOf(false) }
    var importTypeChosen by remember { mutableStateOf("json") } // "json" or "csv"
    var importTargetElement by remember { mutableStateOf("Connectors") } // "Connectors", "Prepositions", "Sentence Patterns"
    var importPasteText by remember { mutableStateOf("") }
    var importStatusMessage by remember { mutableStateOf("") }

    var showBackupDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var restorePasteText by remember { mutableStateOf("") }
    var restoreStatusMessage by remember { mutableStateOf("") }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val jsonString = viewModel.performAllDataExport()
                    context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                        outputStream.write(jsonString.toByteArray(Charsets.UTF_8))
                    }
                    restoreStatusMessage = "✔️ Backup successfully exported to slot!"
                } catch (e: Exception) {
                    restoreStatusMessage = "❌ Export failed: ${e.message}"
                }
            }
        }
    }

    val getContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val inputStream = context.contentResolver.openInputStream(uri)
                    val jsonText = inputStream?.bufferedReader()?.use { it.readText() } ?: ""
                    if (jsonText.isBlank()) {
                        restoreStatusMessage = "❌ Selected backup file is empty!"
                        return@launch
                    }
                    restorePasteText = jsonText
                    restoreStatusMessage = "✔️ Backup file picked and loaded! Press RESTORE NOW below to proceed."
                } catch (e: Exception) {
                    restoreStatusMessage = "❌ Failed to read backup file: ${e.message}"
                }
            }
        }
    }

    var showSettingsDialog by remember { mutableStateOf(false) }
    var showImportExportMenuDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    
    // Cloud Sync States
    var showCloudSyncDialog by remember { mutableStateOf(false) }
    val firebaseUser by viewModel.firebaseUser.collectAsState()
    val diagnosticResult by viewModel.diagnosticResult.collectAsState()
    var loginEmail by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }
    var isRegisterMode by remember { mutableStateOf(false) }
    var cloudAuthErrorMessage by remember { mutableStateOf("") }

    var lastSyncTimeStr by remember {
        mutableStateOf(
            prefs.getString("last_sync_time_str", "Never") ?: "Never"
        )
    }

    LaunchedEffect(syncState) {
        if (syncState == "SUCCESS" && firebaseUser != null) {
            val now = java.util.Date()
            val timeFormat = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.US)
            val todayStr = "Today • " + timeFormat.format(now)
            prefs.edit().putString("last_sync_time_str", todayStr).apply()
            lastSyncTimeStr = todayStr
        }
    }

    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            val idToken = account?.idToken
            if (idToken != null) {
                viewModel.loginWithGoogleCredentials(
                    idToken = idToken,
                    onSuccess = {
                        showCloudSyncDialog = false
                        Toast.makeText(context, "✔️ Cloud Sync Connected!", Toast.LENGTH_SHORT).show()
                    },
                    onError = { err ->
                        cloudAuthErrorMessage = err
                    }
                )
            } else {
                cloudAuthErrorMessage = "Google returned an empty ID Token. Standard Google client misconfiguration. Try registering with Email/Password or Guest Mode below."
            }
        } catch (e: Exception) {
            e.printStackTrace()
            val apiExc = e as? ApiException
            val errMsg = when (apiExc?.statusCode) {
                10 -> "Google Sign-In API Code 10 (DEVELOPER_ERROR).\n\n" +
                      "This means Google has rejected the request because of signature or configuration mismatch.\n\n" +
                      "💡 TO RESOLVE INDEED:\n" +
                      "1. Ensure 'Google' provider is ENABLED in Firebase Console > Authentication > Sign-in method.\n" +
                      "2. Verify that your Firebase project has 'com.aistudio.deutschlingo.wpxvzk' app registered with SHA-1:\n" +
                      "   F7:DB:13:A6:8E:53:B4:44:C7:93:05:0D:08:D9:64:FC:8B:98:A7:34\n" +
                      "3. Open Google Cloud Console > APIs & Services > Credentials, and make sure a Web Client ID of type 'Web application' exists and matches the one in google-services.json."
                7 -> "Network connection timeout."
                else -> e.message ?: "Authentication aborted."
            }
            cloudAuthErrorMessage = "Google Sync Issue:\n$errMsg\n\n💡 FALLBACK: Use 1-Tap Guest Sync or standard Email below to sync instantly!"
        }
    }

    // Rotational infinite animation spec for Simulated Cloud Syncing
    val transition = rememberInfiniteTransition(label = "SyncRotation")
    val rotationAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "CloudSyncSpinner"
    )

    var showSplashScreen by remember { mutableStateOf(true) }

    CompositionLocalProvider(LocalAnimatedItemKeys provides remember { mutableSetOf() }) {
        Crossfade(
        targetState = showSplashScreen,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "AppLoadingTransition"
    ) { showSplash ->
        if (showSplash) {
            SplashScreen(
                onDismiss = { showSplashScreen = false }
            )
        } else if (showOnboarding) {
            UsernameOnboardingScreen(
                viewModel = viewModel,
                onContinue = { onboardingCompleted = true }
            )
        } else {
            // Side Navigation Drawer
            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = activeNoteId == null,
        scrimColor = if (isDark) Color(0xD80D1316) else Color(0xB31E293B),
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = if (isDark) DuoDarkSurface else com.example.ui.theme.PaletteMosslands,
                drawerShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
                modifier = Modifier
                    .width(285.dp)
                    .fillMaxHeight()
                    .border(
                        width = 1.5.dp,
                        color = if (isDark) DuoDarkBorder else DuoLightGray,
                        shape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    // Header with SprachX Title and Theme Toggle (Top-Right corner)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "SprachX",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isDark) DuoDarkText else DuoSlate
                        )
                        
                        IconButton(
                            onClick = {
                                viewModel.setDarkTheme(!isDark)
                            },
                            modifier = Modifier.testTag("theme_toggle_button")
                        ) {
                            Crossfade(
                                targetState = isDark,
                                animationSpec = tween(250),
                                label = "ThemeToggle"
                            ) { targetIsDark ->
                                Text(
                                    text = if (targetIsDark) "🌙" else "☀️",
                                    fontSize = 22.sp
                                )
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))

                    // ====================================================
                    // NEW PREMIUM DRAWER HEADER
                    // ====================================================
                    
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .border(
                                width = 1.dp,
                                color = if (isDark) DuoDarkBorder else DuoLightGray,
                                shape = RoundedCornerShape(24.dp)
                            ),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDark) DuoDarkCard else DuoSoftGray
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        shape = RoundedCornerShape(24.dp),
                        onClick = {
                            viewModel.setScreen("profile")
                            scope.launch { drawerState.close() }
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left: Profile Avatar
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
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
                                    fontSize = 24.sp
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            // Right: Title & Subtitle
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "My Profile",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) DuoDarkText else DuoSlate
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Tap to view your profile",
                                    fontSize = 11.sp,
                                    color = DuoGray,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            // Far Right: Chevron
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Navigate to profile",
                                tint = DuoGray,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // SECTION 1 heading
                    Text(
                        text = "MAIN NAVIGATION",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = DuoGray,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(start = 12.dp, bottom = 8.dp)
                    )

                    // SECTION 1 - MAIN LEARNING NAVIGATION
                    val mainHighlightColor = DuoGreen
                    
                    // Home Selection
                    val isHomeSelected = currentScreen == "home" || currentScreen == ""
                    DrawerMenuItem(
                        title = "Home",
                        icon = Icons.Default.Home,
                        color = mainHighlightColor,
                        isSelected = isHomeSelected,
                        onClick = {
                            viewModel.setScreen("home")
                            scope.launch { drawerState.close() }
                        }
                    )

                    // Learn Selection
                    val isLearnSelected = currentScreen == "learn"
                    DrawerMenuItem(
                        title = "Learn",
                        icon = Icons.Default.School,
                        color = mainHighlightColor,
                        isSelected = isLearnSelected,
                        onClick = {
                            viewModel.startLearningSession(userStats.dailyGoal)
                            scope.launch { drawerState.close() }
                        }
                    )

                    // Practice Selection
                    val isPracticeSelected = currentScreen in listOf(
                        "practice", "connectors", "prepositions", "sentence_patterns",
                        "practice_nouns", "practice_verbs", "practice_adjectives",
                        "practice_others", "topic_practice"
                    )
                    DrawerMenuItem(
                        title = "Practice",
                        icon = Icons.Default.Translate,
                        color = mainHighlightColor,
                        isSelected = isPracticeSelected,
                        onClick = {
                            viewModel.setScreen("practice")
                            scope.launch { drawerState.close() }
                        }
                    )

                    // Revision Selection
                    val isRevisionSelected = currentScreen == "revision"
                    DrawerMenuItem(
                        title = "Revision",
                        icon = Icons.Default.Timeline,
                        color = mainHighlightColor,
                        isSelected = isRevisionSelected,
                        onClick = {
                            viewModel.setScreen("revision")
                            scope.launch { drawerState.close() }
                        }
                    )

                    // Stats Selection
                    val isStatsSelected = currentScreen == "stats"
                    DrawerMenuItem(
                        title = "Stats",
                        icon = Icons.Default.BarChart,
                        color = mainHighlightColor,
                        isSelected = isStatsSelected,
                        onClick = {
                            viewModel.setScreen("stats")
                            scope.launch { drawerState.close() }
                        }
                    )

                    // Leaderboard Selection
                    val isLeaderboardSelected = currentScreen == "leaderboard"
                    DrawerMenuItem(
                        title = "Leaderboard",
                        icon = Icons.Default.EmojiEvents,
                        color = DuoOrange,
                        isSelected = isLeaderboardSelected,
                        onClick = {
                            viewModel.setScreen("leaderboard")
                            scope.launch { drawerState.close() }
                        }
                    )

                    // Study Workspace Selection
                    val isWorkspaceSelected = currentScreen == "workspace"
                    DrawerMenuItem(
                        title = "Study Workspace",
                        icon = Icons.Default.FolderOpen,
                        color = DuoBlue,
                        isSelected = isWorkspaceSelected,
                        onClick = {
                            viewModel.setScreen("workspace")
                            scope.launch { drawerState.close() }
                        }
                    )

                    // DIVIDER / SEPARATOR
                    Spacer(modifier = Modifier.height(14.dp))
                    Divider(
                        color = if (isDark) DuoDarkBorder else DuoLightGray,
                        thickness = 1.dp,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    // SECTION 2 heading
                    Text(
                        text = "UTILITIES & SYSTEM",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = DuoGray,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(start = 12.dp, bottom = 8.dp)
                    )

                    // SECTION 2 - UTILITIES & SETTINGS
                    val utilityHighlightColor = DuoBlue

                    val isEasyWordsSelected = currentScreen == "easy_words"
                    DrawerMenuItem(
                        title = "Easy Words",
                        icon = Icons.Default.Star,
                        color = DuoYellow,
                        isSelected = isEasyWordsSelected,
                        onClick = {
                            viewModel.setScreen("easy_words")
                            scope.launch { drawerState.close() }
                        }
                    )

                    val isLearnedSelected = currentScreen == "done_archive"
                    DrawerMenuItem(
                        title = "Learned Words",
                        icon = Icons.Default.CheckCircle,
                        color = DuoGreen,
                        isSelected = isLearnedSelected,
                        onClick = {
                            viewModel.setScreen("done_archive")
                            scope.launch { drawerState.close() }
                        }
                    )

                    val isVocabSelected = currentScreen == "add_vocab"
                    DrawerMenuItem(
                        title = "Vocabulary Manager",
                        icon = Icons.Default.MenuBook,
                        color = utilityHighlightColor,
                        isSelected = isVocabSelected,
                        onClick = {
                            viewModel.setScreen("add_vocab")
                            scope.launch { drawerState.close() }
                        }
                    )

                    DrawerMenuItem(
                        title = "Import / Export Data",
                        icon = Icons.Default.ImportExport,
                        color = DuoOrange,
                        isSelected = showImportExportMenuDialog,
                        onClick = {
                            showImportExportMenuDialog = true
                            scope.launch { drawerState.close() }
                        }
                    )

                    DrawerMenuItem(
                        title = "Settings",
                        icon = Icons.Default.Settings,
                        color = DuoGray,
                        isSelected = showSettingsDialog,
                        onClick = {
                            showSettingsDialog = true
                            scope.launch { drawerState.close() }
                        }
                    )

                    DrawerMenuItem(
                        title = "About SprachX",
                        icon = Icons.Default.Info,
                        color = DuoOrangeDark,
                        isSelected = showAboutDialog,
                        onClick = {
                            showAboutDialog = true
                            scope.launch { drawerState.close() }
                        }
                    )

                    Spacer(modifier = Modifier.weight(1f))
                    Spacer(modifier = Modifier.height(24.dp))

                    // Footer attribution
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = if (isDark) DuoDarkBorder.copy(alpha = 0.5f) else DuoSoftGray,
                                shape = RoundedCornerShape(24.dp)
                            )
                            .padding(14.dp)
                    ) {
                        Column {
                            Text(
                                text = "SprachX Premium Platform",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) DuoDarkText else DuoSlate
                            )
                            Text(
                                text = "Designed for high immersion spaced-repetition memory locks.",
                                fontSize = 9.sp,
                                color = DuoGray,
                                lineHeight = 12.sp
                            )
                        }
                    }
                }
            }
        }
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            modifier = modifier
                .fillMaxSize()
                .statusBarsPadding(),
            topBar = {
                if (activeNoteId == null) {
                    // Premium customized top bar mimicking reference mockup
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Transparent)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Hamburger Menu Icon inside rounded square card with subtle border
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isDark) DuoDarkCard else DuoSoftGray)
                                        .border(
                                            width = 1.5.dp,
                                            color = if (isDark) DuoDarkBorder else DuoLightGray,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { scope.launch { drawerState.open() } }
                                        .testTag("menu_hamburger_trigger"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Menu,
                                        contentDescription = "Utilities Menu",
                                        tint = if (isDark) DuoDarkText else DuoSlate,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                // Logo Branding: White 'Sprach' + Vivid Green 'X'
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Sprach",
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (isDark) DuoDarkText else DuoSlate,
                                        letterSpacing = 0.2.sp
                                    )
                                    Text(
                                        text = "X",
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFF2BC677),
                                        letterSpacing = 0.2.sp
                                    )
                                }
                            }

                            // Streak & XP Badges
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Streak Flame Pill
                                Box(
                                    modifier = Modifier
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(if (isDark) DuoDarkCard else DuoSoftGray)
                                        .border(
                                            width = 1.5.dp,
                                            color = if (isDark) DuoDarkBorder else DuoLightGray,
                                            shape = RoundedCornerShape(20.dp)
                                        )
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "🔥",
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = "${userStats.streak}",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp,
                                            color = Color(0xFFF97316)
                                        )
                                    }
                                }

                                // XP Star Pill
                                Box(
                                    modifier = Modifier
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(if (isDark) DuoDarkCard else DuoSoftGray)
                                        .border(
                                            width = 1.5.dp,
                                            color = if (isDark) DuoDarkBorder else DuoLightGray,
                                            shape = RoundedCornerShape(20.dp)
                                        )
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "⭐",
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = "${userStats.xp}",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp,
                                            color = Color(0xFFFACC15)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .premiumBackground(isDark)
                    .padding(innerPadding)
            ) {
                AnimatedContent(
                    targetState = currentScreen,
                    transitionSpec = {
                        if (tracker.isForward) {
                            (fadeIn(animationSpec = tween(240, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(
                                        initialOffsetX = { it / 20 },
                                        animationSpec = tween(240, easing = FastOutSlowInEasing)
                                    )) with (
                                fadeOut(animationSpec = tween(200, easing = FastOutSlowInEasing)) +
                                        slideOutHorizontally(
                                            targetOffsetX = { -it / 20 },
                                            animationSpec = tween(200, easing = FastOutSlowInEasing)
                                        ))
                        } else {
                            (fadeIn(animationSpec = tween(200, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(
                                        initialOffsetX = { -it / 20 },
                                        animationSpec = tween(200, easing = FastOutSlowInEasing)
                                    )) with (
                                fadeOut(animationSpec = tween(180, easing = FastOutSlowInEasing)) +
                                        slideOutHorizontally(
                                            targetOffsetX = { it / 20 },
                                            animationSpec = tween(180, easing = FastOutSlowInEasing)
                                        ))
                        }
                    },
                    label = "AppScreenSwitch"
                ) { screen ->
                    when (screen) {
                        "home" -> HomeScreen(viewModel = viewModel)
                        "profile" -> ProfileScreen(
                            viewModel = viewModel,
                            onBackupStatusClick = { showCloudSyncDialog = true }
                        )
                        "learn" -> LearnScreen(viewModel = viewModel)
                        "practice" -> PracticeSelectionScreen(viewModel = viewModel)
                        "revision" -> RevisionScreen(viewModel = viewModel)
                        "stats" -> StatisticsScreen(viewModel = viewModel)
                        "leaderboard" -> LeaderboardScreen(viewModel = viewModel)
                        "workspace" -> StudyWorkspaceScreen(viewModel = viewModel)
                        "add_vocab" -> VocabularyManagerScreen(viewModel = viewModel)
                        "easy_words" -> EasyWordsScreen(viewModel = viewModel)
                        "done_archive" -> DoneArchiveScreen(viewModel = viewModel)
                        "connectors" -> ConnectorsScreen(viewModel = viewModel)
                        "prepositions" -> PrepositionsScreen(viewModel = viewModel)
                        "sentence_patterns" -> SentencePatternsScreen(viewModel = viewModel)
                        "practice_nouns" -> PracticeScreen(viewModel = viewModel, type = "Noun")
                        "practice_verbs" -> PracticeScreen(viewModel = viewModel, type = "Verb")
                        "practice_adjectives" -> PracticeScreen(viewModel = viewModel, type = "Adjective")
                        "practice_others" -> OthersPracticeScreen(viewModel = viewModel)
                        "topic_practice" -> TopicPracticeScreen(viewModel = viewModel)
                        else -> HomeScreen(viewModel = viewModel)
                    }
                }
            }
        }
    }

    // ==========================================
    // OVERLAY CENTRAL DIALOG WINDOWS DEFINED HERE
    // ==========================================

    // 1. Unified CSV/JSON Importer Dialog Overlays
    if (showImportDialog) {
        AlertDialog(
            modifier = Modifier.dialogFadeScale(),
            onDismissRequest = { showImportDialog = false },
            title = {
                Text(
                    text = "Import Grammar ${importTypeChosen.uppercase()}",
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = if (isDark) DuoDarkText else DuoSlate
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Specify element destination:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = DuoGray
                    )

                    // Target Element dropdown choices
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf("Connectors", "Prepositions", "Sentence Patterns").forEach { dest ->
                            val isSel = importTargetElement == dest
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(
                                        color = if (isSel) DuoBlue.copy(alpha = 0.2f) else if (isDark) DuoDarkCard else DuoSoftGray,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isSel) DuoBlue else Color.Transparent,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { importTargetElement = dest }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dest.split(" ")[0],
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSel) DuoBlueDark else DuoGray
                                )
                            }
                        }
                    }

                    // Input Textbox
                    OutlinedTextField(
                        value = importPasteText,
                        onValueChange = { importPasteText = it },
                        placeholder = {
                            Text(
                                text = if (importTypeChosen == "json") "Paste JSON array structure..."
                                else "Paste header-less CSV records...",
                                fontSize = 12.sp
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                            unfocusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                            focusedBorderColor = DuoBlue,
                            unfocusedBorderColor = if (isDark) DuoDarkBorder else DuoLightGray,
                            focusedContainerColor = if (isDark) DuoDarkCard else DuoSoftGray,
                            unfocusedContainerColor = if (isDark) DuoDarkCard else DuoSoftGray
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    )

                    if (importStatusMessage.isNotEmpty()) {
                        Text(
                            text = importStatusMessage,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = if (importStatusMessage.contains("✔️")) DuoGreenDark else DuoOrangeDark
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (importPasteText.isBlank()) {
                            importStatusMessage = "❌ Paste payload cannot be empty!"
                            return@Button
                        }
                        val result = try {
                            if (importTypeChosen == "json") {
                                when (importTargetElement) {
                                    "Connectors" -> viewModel.importJsonConnectors(importPasteText)
                                    "Prepositions" -> viewModel.importJsonPrepositions(importPasteText)
                                    else -> viewModel.importJsonSentencePatterns(importPasteText)
                                }
                            } else {
                                when (importTargetElement) {
                                    "Connectors" -> viewModel.importCsvConnectors(importPasteText)
                                    "Prepositions" -> viewModel.importCsvPrepositions(importPasteText)
                                    else -> viewModel.importCsvSentencePatterns(importPasteText)
                                }
                            }
                        } catch (e: Exception) {
                            Result.failure(e)
                        }

                        if (result.isSuccess) {
                            val count = result.getOrNull() ?: 0
                            importStatusMessage = "✔️ Imported $count $importTargetElement records successfully!"
                            importPasteText = ""
                        } else {
                            val err = result.exceptionOrNull()?.message ?: "Parsing error"
                            importStatusMessage = "❌ Error: $err"
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DuoBlue)
                ) {
                    Text("IMPORT NOW", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("CLOSE", color = DuoGray)
                }
            },
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray,
            shape = RoundedCornerShape(28.dp)
        )
    }

    // 2. Export cloud backup payload token
    if (showBackupDialog) {
        var backupString by remember { mutableStateOf("Generating full system offline backup...") }
        LaunchedEffect(Unit) {
            try {
                backupString = viewModel.performAllDataExport()
            } catch (e: Exception) {
                backupString = "Failed to generate backup: ${e.message}"
            }
        }

        AlertDialog(
            modifier = Modifier.dialogFadeScale(),
            onDismissRequest = { showBackupDialog = false },
            title = {
                Text(
                    text = "Backup Export Center",
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = if (isDark) DuoDarkText else DuoSlate
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "To safeguard your entire learning history, vocabulary base, progress logs, XP, and streak statistics, download the offline backup file or copy the raw system payload below:",
                        fontSize = 12.sp,
                        color = DuoGray
                    )

                    Button(
                        onClick = { createDocumentLauncher.launch("sprachix_backup_v1.json") },
                        colors = ButtonDefaults.buttonColors(containerColor = DuoGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(20.dp))
                            Text("SAVE BACKUP AS FILE", fontWeight = FontWeight.Black, fontSize = 13.sp, color = Color.White)
                        }
                    }

                    if (restoreStatusMessage.isNotEmpty() && restoreStatusMessage.contains("successfully")) {
                        Text(
                            text = restoreStatusMessage,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = DuoGreenDark,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Divider(color = if (isDark) DuoDarkBorder else DuoLightGray, modifier = Modifier.padding(vertical = 4.dp))

                    Text(
                        text = "Or copy raw backup stream:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DuoGray
                    )

                    OutlinedTextField(
                        value = backupString,
                        onValueChange = {},
                        readOnly = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                            unfocusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                            focusedBorderColor = DuoGray,
                            unfocusedBorderColor = if (isDark) DuoDarkBorder else DuoLightGray,
                            focusedContainerColor = if (isDark) DuoDarkCard else DuoSoftGray,
                            unfocusedContainerColor = if (isDark) DuoDarkCard else DuoSoftGray
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showBackupDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = DuoGreen)
                ) {
                    Text("OK, COPIED", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray,
            shape = RoundedCornerShape(28.dp)
        )
    }

    // 3. Restore stats backup system
    if (showRestoreDialog) {
        AlertDialog(
            modifier = Modifier.dialogFadeScale(),
            onDismissRequest = { showRestoreDialog = false },
            title = {
                Text(
                    text = "Restore Secure Backup",
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = if (isDark) DuoDarkText else DuoSlate
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "To restore your system snapshot, pick a backup .json file from your device, or paste the raw JSON state token below:",
                        fontSize = 12.sp,
                        color = DuoGray
                    )

                    Button(
                        onClick = { getContentLauncher.launch("*/*") },
                        colors = ButtonDefaults.buttonColors(containerColor = DuoBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(20.dp))
                            Text("CHOOSE BACKUP FILE", fontWeight = FontWeight.Black, fontSize = 13.sp, color = Color.White)
                        }
                    }

                    Divider(color = if (isDark) DuoDarkBorder else DuoLightGray, modifier = Modifier.padding(vertical = 4.dp))

                    Text(
                        text = "Or paste raw JSON backup token:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DuoGray
                    )

                    OutlinedTextField(
                        value = restorePasteText,
                        onValueChange = { restorePasteText = it },
                        placeholder = { Text("Paste matching JSON state payload...") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                            unfocusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                            focusedBorderColor = DuoBlue,
                            unfocusedBorderColor = if (isDark) DuoDarkBorder else DuoLightGray,
                            focusedContainerColor = if (isDark) DuoDarkCard else DuoSoftGray,
                            unfocusedContainerColor = if (isDark) DuoDarkCard else DuoSoftGray
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                    )

                    if (restoreStatusMessage.isNotEmpty()) {
                        Text(
                            text = restoreStatusMessage,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = if (restoreStatusMessage.contains("✔️")) DuoGreenDark else DuoOrangeDark
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (restorePasteText.isBlank()) {
                            restoreStatusMessage = "❌ Backup token stream is empty!"
                            return@Button
                        }
                        scope.launch {
                            try {
                                if (restorePasteText.contains("\"vocabularies\"")) {
                                    // High-fidelity full database restore
                                    restoreStatusMessage = "Restoring full database snapshot..."
                                    val result = viewModel.performAllDataRestore(restorePasteText)
                                    if (result.isSuccess) {
                                        restoreStatusMessage = "✔️ Full offline database restored perfectly!"
                                    } else {
                                        restoreStatusMessage = "❌ Restore failed: " + result.exceptionOrNull()?.message
                                    }
                                } else {
                                    // Fallback to legacy stats extract
                                    val streakIdx = restorePasteText.indexOf("\"streak\":")
                                    val xpIdx = restorePasteText.indexOf("\"xp\":")
                                    val goalIdx = restorePasteText.indexOf("\"dailyGoal\":")

                                    if (streakIdx == -1 || xpIdx == -1) {
                                        restoreStatusMessage = "❌ Invalid backup token format!"
                                        return@launch
                                    }

                                    fun extractIntVal(anchor: String): Int {
                                        val start = restorePasteText.indexOf(anchor) + anchor.length
                                        var end = restorePasteText.indexOf(",", start)
                                        if (end == -1) end = restorePasteText.indexOf("}", start)
                                        val trimmed = restorePasteText.substring(start, end).replace(":", "").trim()
                                        return trimmed.toIntOrNull() ?: 0
                                    }

                                    val restoredStreak = extractIntVal("\"streak\":")
                                    val restoredXp = extractIntVal("\"xp\":")
                                    val restoredGoal = if (goalIdx != -1) extractIntVal("\"dailyGoal\":") else 20

                                    viewModel.restoreBackupStats(
                                        streak = restoredStreak,
                                        xp = restoredXp,
                                        dailyGoal = restoredGoal
                                    )

                                    restoreStatusMessage = "✔️ Legacy restore finished flawlessly! Streak: $restoredStreak, XP: $restoredXp."
                                }
                            } catch (e: Exception) {
                                restoreStatusMessage = "❌ Parsing failed: " + e.localizedMessage
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DuoBlue)
                ) {
                    Text("RESTORE NOW", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDialog = false }) {
                    Text("DISMISS", color = DuoGray)
                }
            },
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray,
            shape = RoundedCornerShape(28.dp)
        )
    }

    // 4. Central settings modal
    if (showSettingsDialog) {
        val presets = listOf(5, 10, 20, 50)
        var customModeActive by remember(userStats.dailyGoal) {
            mutableStateOf(userStats.dailyGoal !in presets)
        }
        var customGoalText by remember(userStats.dailyGoal) {
            mutableStateOf(if (userStats.dailyGoal !in presets) userStats.dailyGoal.toString() else "")
        }
        var validationError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            modifier = Modifier.dialogFadeScale(),
            onDismissRequest = { showSettingsDialog = false },
            title = {
                Text(
                    text = "System Action Settings",
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = if (isDark) DuoDarkText else DuoSlate
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Customize active spacing parameters, daily objectives, and database integrity checks below:",
                        fontSize = 12.sp,
                        color = DuoGray
                    )

                    // 1. Spaced Repetition Simulator Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Review Simulator Mode",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) DuoDarkText else DuoSlate
                            )
                            Text(
                                text = "Intervals scaled in minutes",
                                fontSize = 10.sp,
                                color = DuoGray
                            )
                        }
                        Switch(
                            checked = isDebugMode,
                            onCheckedChange = { viewModel.toggleDebugMode(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = DuoOrange,
                                checkedTrackColor = DuoOrangeLight
                            )
                        )
                    }

                    Divider(color = if (isDark) DuoDarkBorder else DuoLightGray)

                    // Sound Effects Settings Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sound Effects",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) DuoDarkText else DuoSlate
                            )
                            Text(
                                text = "Play satisfying audio feedback",
                                fontSize = 10.sp,
                                color = DuoGray
                            )
                        }
                        Switch(
                            checked = soundEffectsEnabled,
                            onCheckedChange = { viewModel.toggleSoundEffects(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = DuoGreen,
                                checkedTrackColor = DuoGreen.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier.testTag("sound_effects_switch")
                        )
                    }

                    Divider(color = if (isDark) DuoDarkBorder else DuoLightGray)

                    // Haptic Feedback Settings Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Haptic Feedback",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) DuoDarkText else DuoSlate
                            )
                            Text(
                                text = "Feel premium haptic vibration on mistakes",
                                fontSize = 10.sp,
                                color = DuoGray
                            )
                        }
                        Switch(
                            checked = hapticFeedbackEnabled,
                            onCheckedChange = { viewModel.toggleHapticFeedback(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = DuoGreen,
                                checkedTrackColor = DuoGreen.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier.testTag("haptic_feedback_switch")
                        )
                    }

                    Divider(color = if (isDark) DuoDarkBorder else DuoLightGray)

                    // 2. Adjust daily goal limit
                    Column {
                        Text(
                            text = "Daily Word Goal target:",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) DuoDarkText else DuoSlate,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            presets.forEach { limit ->
                                val isSel = userStats.dailyGoal == limit && !customModeActive
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .background(
                                            color = if (isSel) DuoGreen.copy(alpha = 0.2f) else if (isDark) DuoDarkCard else DuoSoftGray,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable { 
                                            customModeActive = false
                                            viewModel.setDailyGoal(limit) 
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$limit",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp,
                                        color = if (isSel) DuoGreenDark else DuoGray
                                    )
                                }
                            }
                            
                            // Custom Option Button
                            val isCustomSel = customModeActive
                            Box(
                                modifier = Modifier
                                    .weight(1.2f)
                                    .background(
                                        color = if (isCustomSel) DuoGreen.copy(alpha = 0.2f) else if (isDark) DuoDarkCard else DuoSoftGray,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { 
                                        customModeActive = true 
                                        if (userStats.dailyGoal in presets) {
                                            customGoalText = "15"
                                            viewModel.setDailyGoal(15)
                                        } else {
                                            customGoalText = userStats.dailyGoal.toString()
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Custom",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp,
                                    color = if (isCustomSel) DuoGreenDark else DuoGray
                                )
                            }
                        }

                        if (customModeActive) {
                            Spacer(modifier = Modifier.height(10.dp))
                            
                            OutlinedTextField(
                                value = customGoalText,
                                onValueChange = { newValue ->
                                    val filtered = newValue.filter { it.isDigit() }
                                    if (filtered.length <= 4) {
                                        customGoalText = filtered
                                        if (filtered.isNotEmpty()) {
                                            val parsed = filtered.toIntOrNull()
                                            if (parsed == null || parsed < 1 || parsed > 500) {
                                                validationError = "Goal must be between 1 and 500"
                                            } else {
                                                validationError = null
                                                viewModel.setDailyGoal(parsed)
                                            }
                                        } else {
                                            validationError = "Please enter a value"
                                        }
                                    }
                                },
                                label = { Text("Custom Daily Goal") },
                                isError = validationError != null,
                                supportingText = {
                                    if (validationError != null) {
                                        Text(validationError!!, color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                                    } else {
                                        Text("Valid range: 1 - 500 words", color = DuoGray, fontSize = 11.sp)
                                    }
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        val parsed = customGoalText.toIntOrNull()
                                        if (parsed != null && parsed in 1..500) {
                                            viewModel.setDailyGoal(parsed)
                                        }
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth(),
                                trailingIcon = {
                                    if (validationError == null && customGoalText.isNotEmpty()) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Valid Input",
                                            tint = DuoGreen
                                        )
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DuoGreen,
                                    unfocusedBorderColor = if (isDark) DuoDarkBorder else DuoLightGray,
                                    focusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                                    unfocusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                                    errorBorderColor = MaterialTheme.colorScheme.error
                                ),
                                singleLine = true
                            )
                        }
                    }

                    Divider(color = if (isDark) DuoDarkBorder else DuoLightGray)

                    // 3. Reset All Learning Data
                    Button(
                        onClick = {
                            viewModel.resetProgress()
                            showSettingsDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.DeleteForever, "Safe erase DB", tint = Color.White)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("RESET ALL PROGRESS & DB", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = Color.White)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { 
                        if (customModeActive) {
                            val parsed = customGoalText.toIntOrNull()
                            if (parsed != null && parsed in 1..500) {
                                viewModel.setDailyGoal(parsed)
                                showSettingsDialog = false
                            } else {
                                validationError = "Goal must be between 1 and 500"
                            }
                        } else {
                            showSettingsDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DuoGreen)
                ) {
                    Text("SAVE & DONE", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray,
            shape = RoundedCornerShape(28.dp)
        )
    }

    // 5. Consolidated Data Import & Export Center Dialog
    if (showImportExportMenuDialog) {
        AlertDialog(
            modifier = Modifier.dialogFadeScale(),
            onDismissRequest = { showImportExportMenuDialog = false },
            title = {
                Text(
                    text = "Data Import & Export Center",
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = if (isDark) DuoDarkText else DuoSlate
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Choose a utility action below to load or back up your German practice database:",
                        fontSize = 12.sp,
                        color = DuoGray,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )

                    // Card 1: Import JSON
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDark) DuoDarkCard else DuoSoftGray
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                importTypeChosen = "json"
                                importPasteText = ""
                                importStatusMessage = ""
                                showImportDialog = true
                                showImportExportMenuDialog = false
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Code, contentDescription = null, tint = DuoBlue, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Import JSON Data", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (isDark) DuoDarkText else DuoSlate)
                                Text("Bulk import preformatted grammar arrays", fontSize = 11.sp, color = DuoGray)
                            }
                        }
                    }

                    // Card 2: Import CSV
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDark) DuoDarkCard else DuoSoftGray
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                importTypeChosen = "csv"
                                importPasteText = ""
                                importStatusMessage = ""
                                showImportDialog = true
                                showImportExportMenuDialog = false
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, tint = DuoOrange, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Import CSV Rows", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (isDark) DuoDarkText else DuoSlate)
                                Text("Comma-separated raw spreadsheet records", fontSize = 11.sp, color = DuoGray)
                            }
                        }
                    }

                    // Card 3: Export Backup
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDark) DuoDarkCard else DuoSoftGray
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showBackupDialog = true
                                showImportExportMenuDialog = false
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, tint = DuoYellow, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Export Cloud Backup", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (isDark) DuoDarkText else DuoSlate)
                                Text("Get your secure system snapshot token", fontSize = 11.sp, color = DuoGray)
                            }
                        }
                    }

                    // Card 4: Restore Backup
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDark) DuoDarkCard else DuoSoftGray
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                restorePasteText = ""
                                restoreStatusMessage = ""
                                showRestoreDialog = true
                                showImportExportMenuDialog = false
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, tint = DuoOrangeDark, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Restore Data Backup", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (isDark) DuoDarkText else DuoSlate)
                                Text("Restore XP and streak stats from token", fontSize = 11.sp, color = DuoGray)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showImportExportMenuDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = DuoGreen)
                ) {
                    Text("DONE", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray,
            shape = RoundedCornerShape(28.dp)
        )
    }

    // 6. About Sprachix Premium Dialog
    if (showAboutDialog) {
        val uriHandler = LocalUriHandler.current
        AlertDialog(
            modifier = Modifier.dialogFadeScale(),
            onDismissRequest = { showAboutDialog = false },
            title = null,
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // TOP SECTION: Close/Back button & Centered Title
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { showAboutDialog = false },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Close",
                                tint = if (isDark) DuoDarkText else DuoSlate,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        
                        Text(
                            text = "About",
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp,
                            color = if (isDark) DuoDarkText else DuoSlate,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 40.dp) // Balances and centers the title
                        )
                    }

                    // HERO CARD (Premium glowing hero card with glassmorphism styling)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                                    colors = if (isDark) {
                                        listOf(DuoDarkSurface, DuoDarkCard.copy(alpha = 0.8f))
                                    } else {
                                        listOf(DuoGreenLight.copy(alpha = 0.5f), DuoSoftGray)
                                    }
                                ),
                                shape = RoundedCornerShape(20.dp)
                            )
                            .border(
                                width = 1.5.dp,
                                brush = androidx.compose.ui.graphics.Brush.radialGradient(
                                    colors = listOf(
                                        DuoGreen.copy(alpha = 0.7f),
                                        DuoGreen.copy(alpha = 0.1f)
                                    )
                                ),
                                shape = RoundedCornerShape(20.dp)
                            )
                            .padding(vertical = 24.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Emblem / Flag replaced by clean transparent sprachix_symbol
                            Image(
                                painter = painterResource(id = com.example.R.drawable.sprachix_symbol),
                                contentDescription = "SprachX Logo",
                                modifier = Modifier.size(54.dp)
                            )

                            Spacer(modifier = Modifier.height(2.dp))

                            // App Name: "Sprach" + Clickable X Logo representing the final letter "X"
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "Sprach",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 24.sp,
                                    color = if (isDark) DuoDarkText else DuoSlate,
                                    letterSpacing = 0.5.sp
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            try {
                                                val intent = android.content.Intent(
                                                    android.content.Intent.ACTION_VIEW,
                                                    android.net.Uri.parse("twitter://user?screen_name=SprachX")
                                                )
                                                intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                context.startActivity(intent)
                                            } catch (e: Exception) {
                                                try {
                                                    uriHandler.openUri("https://x.com/SprachX")
                                                } catch (ex: Exception) {
                                                    // no-op
                                                }
                                            }
                                        }
                                        .padding(horizontal = 2.dp, vertical = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = com.example.R.drawable.ic_x_logo),
                                        contentDescription = "SprachX Link",
                                        tint = if (isDark) DuoDarkText else DuoSlate,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            // Glass / Neon glowing version badge
                            Box(
                                modifier = Modifier
                                    .background(
                                        color = DuoGreen.copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(50.dp)
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = DuoGreen.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(50.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Version 1.0.0",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = DuoGreenDark,
                                    letterSpacing = 0.5.sp
                                )
                            }

                            // Subtle small creation date below the version badge
                            Text(
                                text = "Created : 01/06/2026",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Normal,
                                color = if (isDark) DuoDarkText.copy(alpha = 0.45f) else DuoGray.copy(alpha = 0.6f),
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.padding(top = 2.dp)
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            // Subtitles
                            Text(
                                text = "Learn German smarter.",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = if (isDark) DuoDarkText.copy(alpha = 0.9f) else DuoSlate,
                                textAlign = TextAlign.Center
                            )

                            Text(
                                text = "Vocabulary • Grammar • Practice",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = DuoGray,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // ABOUT CARD (Compact description)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = if (isDark) DuoDarkSurface.copy(alpha = 0.5f) else DuoSoftGray.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = if (isDark) DuoDarkBorder.copy(alpha = 0.5f) else DuoLightGray,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .padding(14.dp)
                    ) {
                        Text(
                            text = "SprachX combines vocabulary, grammar, spaced repetition, and sentence practice into one focused learning experience.",
                            fontSize = 12.sp,
                            color = if (isDark) DuoDarkText.copy(alpha = 0.85f) else DuoSlate.copy(alpha = 0.9f),
                            lineHeight = 16.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // DEVELOPER CARD (Sleek minimalist biography)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = if (isDark) DuoDarkSurface.copy(alpha = 0.5f) else DuoSoftGray,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = if (isDark) DuoDarkBorder.copy(alpha = 0.6f) else DuoLightGray,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Avatar monogram circle with accent border
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(DuoGreen.copy(alpha = 0.15f), CircleShape)
                                .border(
                                    width = 1.5.dp,
                                    color = DuoGreen,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "MH",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = DuoGreenDark
                            )
                        }
                        
                        Spacer(modifier = Modifier.width(12.dp))
                        
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Md Najmul Haque",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                color = if (isDark) DuoDarkText else DuoSlate
                            )
                            Text(
                                text = "Building immersive tools for smarter German learning.",
                                fontSize = 11.sp,
                                color = DuoGray,
                                lineHeight = 14.sp
                            )
                        }
                    }

                    // SOCIAL SECTION (Modern horizontal glowing deck)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "CONNECT WITH THE DEVELOPER",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = DuoGray,
                            letterSpacing = 1.sp
                        )
                        
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Facebook Button
                            SocialIconCircle(
                                iconResId = com.example.R.drawable.ic_facebook_logo,
                                color = DuoBlueDark,
                                isDark = isDark,
                                onClick = {
                                    try {
                                        val intent = android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse("fb://facewebmodal/f?href=https://www.facebook.com/Najmul37x")
                                        )
                                        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(intent)
                                    } catch (e: Exception) {
                                        try {
                                            uriHandler.openUri("https://www.facebook.com/Najmul37x")
                                        } catch (ex: Exception) {
                                            // no-op
                                        }
                                    }
                                }
                            )

                            // Instagram Button
                            SocialIconCircle(
                                iconResId = com.example.R.drawable.ic_instagram_logo,
                                color = Color(0xFFE1306C),
                                isDark = isDark,
                                onClick = {
                                    try {
                                        val intent = android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse("http://instagram.com/_u/najmul37x")
                                        )
                                        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(intent)
                                    } catch (e: Exception) {
                                        try {
                                            uriHandler.openUri("https://www.instagram.com/najmul37x")
                                        } catch (ex: Exception) {
                                            // no-op
                                        }
                                    }
                                }
                            )

                            // Twitter Button
                            SocialIconCircle(
                                iconResId = com.example.R.drawable.ic_x_logo,
                                color = if (isDark) Color.White else Color(0xFF0F1419),
                                isDark = isDark,
                                onClick = {
                                    try {
                                        val intent = android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse("twitter://user?screen_name=Najmul37x")
                                        )
                                        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(intent)
                                    } catch (e: Exception) {
                                        try {
                                            uriHandler.openUri("https://x.com/Najmul37x")
                                        } catch (ex: Exception) {
                                            // no-op
                                        }
                                    }
                                }
                            )

                            // Reddit Button
                            SocialIconCircle(
                                iconResId = com.example.R.drawable.ic_reddit_logo,
                                color = DuoOrange,
                                isDark = isDark,
                                onClick = {
                                    try {
                                        uriHandler.openUri("https://www.reddit.com/u/Najmul121/")
                                    } catch (ex: Exception) {
                                        // no-op
                                    }
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray,
            shape = RoundedCornerShape(28.dp)
        )
    }

    // 7. Cloud Sync Hub Dialog
    if (showCloudSyncDialog) {
        AlertDialog(
            modifier = Modifier.dialogFadeScale(),
            onDismissRequest = { 
                showCloudSyncDialog = false 
                cloudAuthErrorMessage = ""
            },
            title = null,
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Title block
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { 
                            showCloudSyncDialog = false 
                            cloudAuthErrorMessage = ""
                        }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = if (isDark) DuoDarkText else DuoSlate)
                        }
                        Text(
                            text = "SprachX Cloud Hub",
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp,
                            color = if (isDark) DuoDarkText else DuoSlate,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f).padding(end = 40.dp)
                        )
                    }

                    if (firebaseUser != null) {
                        // LOGGED IN VIEW
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDark) DuoDarkSurface else DuoSoftGray
                            ),
                            modifier = Modifier.fillMaxWidth().border(1.dp, DuoGreen.copy(alpha = 0.3f), RoundedCornerShape(24.dp)),
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(60.dp).background(DuoGreen.copy(alpha = 0.15f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Cloud, contentDescription = null, tint = DuoGreen, modifier = Modifier.size(32.dp))
                                }
                                
                                Text(
                                    text = "Connected & Active",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = if (isDark) DuoDarkText else DuoSlate
                                )
                                
                                Text(
                                    text = "Logged in as ${firebaseUser?.email ?: "Guest Sync Account"}",
                                    fontSize = 12.sp,
                                    color = DuoGray,
                                    textAlign = TextAlign.Center
                                )
                                
                                Text(
                                    text = "ID: ${firebaseUser?.uid?.take(12)}...",
                                    fontSize = 10.sp,
                                    color = DuoGray.copy(alpha = 0.6f),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // ACTIONS DECK
                        Text(
                            text = "CLOUD SYNC CONTROLS",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = DuoGray,
                            letterSpacing = 1.sp
                        )

                        // 1. Force upload Button Card
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                            modifier = Modifier.fillMaxWidth().clickable {
                                viewModel.forceCloudSyncUpload(
                                    onSuccess = {
                                        Toast.makeText(context, "✔️ Live progress saved to Firestore!", Toast.LENGTH_SHORT).show()
                                    },
                                    onError = { err ->
                                        Toast.makeText(context, "❌ Sync Upload Failed: $err", Toast.LENGTH_LONG).show()
                                    }
                                )
                            }
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(36.dp).background(DuoGreen.copy(alpha = 0.15f), CircleShape), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null, tint = DuoGreen, modifier = Modifier.size(20.dp))
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text("Force Save to Cloud", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (isDark) DuoDarkText else DuoSlate)
                                    Text("Push local vocabulary and progress immediately", fontSize = 11.sp, color = DuoGray)
                                }
                            }
                        }

                        // 2. Force restore Button Card
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                            modifier = Modifier.fillMaxWidth().clickable {
                                viewModel.forceCloudSyncRestore(
                                    onSuccess = {
                                        Toast.makeText(context, "✔️ Successfully pulled and restored Firestore backup!", Toast.LENGTH_SHORT).show()
                                    },
                                    onError = { err ->
                                        Toast.makeText(context, "❌ Sync Restore Failed: $err", Toast.LENGTH_LONG).show()
                                    }
                                )
                            }
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(36.dp).background(DuoBlue.copy(alpha = 0.15f), CircleShape), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.CloudDownload, contentDescription = null, tint = DuoBlue, modifier = Modifier.size(20.dp))
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text("Force Pull from Cloud", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (isDark) DuoDarkText else DuoSlate)
                                    Text("Overwrite local state with remote Firestore snapshot", fontSize = 11.sp, color = DuoGray)
                                }
                            }
                        }

                        // 3. Interactive Diagnostic Test Sandbox
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "INTEGRATION TEST SANDBOX",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = DuoGray,
                            letterSpacing = 1.sp
                        )

                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                            modifier = Modifier.fillMaxWidth().border(1.dp, (if (isDark) Color.DarkGray else Color.LightGray), RoundedCornerShape(12.dp)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.BugReport, 
                                        contentDescription = null, 
                                        tint = DuoOrange, 
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Measurable Firestore Proof", 
                                        fontWeight = FontWeight.Bold, 
                                        fontSize = 13.sp, 
                                        color = if (isDark) DuoDarkText else DuoSlate
                                    )
                                }
                                
                                Text(
                                    text = "Click to run a live trace: (1) Adds exactly 1 temporary word to local DB, (2) Checks export, (3) Saves to Firestore, (4) Downloads snapshot, (5) Asserts sync counts matched.",
                                    fontSize = 11.sp,
                                    color = DuoGray,
                                    lineHeight = 15.sp
                                )

                                Button(
                                    onClick = { viewModel.executeLiveDiagnosticTest() },
                                    enabled = !diagnosticResult.isRunning,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = DuoOrange,
                                        disabledContainerColor = DuoOrange.copy(alpha = 0.5f)
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    if (diagnosticResult.isRunning) {
                                        Text("Running Live Sync Assertion Test...", fontWeight = FontWeight.Bold)
                                    } else {
                                        Text("Run Firestore Assertion Test (Measurable Proof)", fontWeight = FontWeight.Bold)
                                    }
                                }

                                if (diagnosticResult.logs.isNotEmpty()) {
                                    Divider(color = if (isDark) Color.DarkGray else Color.LightGray)
                                    
                                    Text(
                                        text = "TEST REPORTS & ASSERTIONS:",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDark) DuoDarkText else DuoSlate
                                    )

                                    // Display precise counts in high-contrast metadata rows
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                if (isDark) Color.Black.copy(alpha = 0.3f) else DuoSoftGray,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .padding(8.dp)
                                    ) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Initial Local Vocab Count:", fontSize = 11.sp, color = DuoGray)
                                            Text("${diagnosticResult.localCountBefore}", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = if (isDark) DuoDarkText else DuoSlate)
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Local Count (After Add 1 Word):", fontSize = 11.sp, color = DuoGray)
                                            Text("${diagnosticResult.localCountAfterAdd}", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = if (isDark) DuoDarkText else DuoSlate)
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Exported Backup Vocab Count:", fontSize = 11.sp, color = DuoGray)
                                            Text("${diagnosticResult.exportedCount}", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = if (isDark) DuoDarkText else DuoSlate)
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("backupJson size (chars):", fontSize = 11.sp, color = DuoGray)
                                            Text("${diagnosticResult.backupJsonSize}", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = if (isDark) DuoDarkText else DuoSlate)
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("backupJson EXACT byte size:", fontSize = 11.sp, color = DuoGray)
                                            val color = if (diagnosticResult.exceedsFirestoreLimit) DuoOrangeDark else if (isDark) DuoDarkText else DuoSlate
                                            Text("${diagnosticResult.backupJsonBytes} bytes", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = color)
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Firestore Doc Max Allowed Size:", fontSize = 11.sp, color = DuoGray)
                                            Text("1,048,576 bytes (1 MiB)", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = if (isDark) DuoDarkText else DuoSlate)
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Exceeds Firestore 1MB Limit?", fontSize = 11.sp, color = DuoGray)
                                            val exceedsText = if (diagnosticResult.backupJsonBytes == 0) "UNKNOWN" else if (diagnosticResult.exceedsFirestoreLimit) "YES (CRITICAL LIMIT EXCEEDED)" else "NO (SAFE)"
                                            val exceedsColor = if (diagnosticResult.exceedsFirestoreLimit) DuoOrangeDark else DuoGreen
                                            Text(exceedsText, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = exceedsColor)
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("uploadBackupToFirestore() status:", fontSize = 11.sp, color = DuoGray)
                                            val uploadText = when(diagnosticResult.uploadSuccess) {
                                                true -> "SUCCESSFUL"
                                                false -> "FAILED"
                                                else -> "PENDING"
                                            }
                                            val uploadColor = if (diagnosticResult.uploadSuccess == true) DuoGreen else DuoOrangeDark
                                            Text(uploadText, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = uploadColor)
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("users/{uid} Remote Firestore XP:", fontSize = 11.sp, color = DuoGray)
                                            Text("${diagnosticResult.remoteXp}", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = if (isDark) DuoDarkText else DuoSlate)
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("users/{uid} Downloaded Vocab Count:", fontSize = 11.sp, color = DuoGray)
                                            Text("${diagnosticResult.downloadedVocabCount}", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = if (isDark) DuoDarkText else DuoSlate)
                                        }
                                        
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Divider(color = if (isDark) Color.DarkGray.copy(alpha = 0.5f) else Color.LightGray.copy(alpha = 0.5f))
                                        Spacer(modifier = Modifier.height(4.dp))

                                        Text(
                                            text = "Verification Result:",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDark) DuoDarkText.copy(alpha = 0.7f) else DuoSlate.copy(alpha = 0.7f)
                                        )
                                        Text(
                                            text = diagnosticResult.verificationResult.ifEmpty { "Awaiting test execution..." },
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp,
                                            color = if (diagnosticResult.verificationResult.startsWith("SUCCESS")) DuoGreen else DuoOrangeDark
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Text(
                                        text = "LIVE EXECUTION LOGS:",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDark) DuoDarkText else DuoSlate
                                    )

                                    // Scrollable terminal console block for logs
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(130.dp)
                                            .background(
                                                color = if (isDark) Color(0xFF111111) else Color(0xFFF0F0F0),
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = diagnosticResult.logs,
                                            fontSize = 9.sp,
                                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                            color = if (isDark) Color(0xFF80FF80) else Color(0xFF006600),
                                            lineHeight = 12.sp,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .verticalScroll(rememberScrollState())
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Button(
                            onClick = { 
                                viewModel.logoutFromCloud()
                                Toast.makeText(context, "Logged out from cloud", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DuoOrangeDark),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Logout Session", color = Color.White, fontWeight = FontWeight.Bold)
                        }

                    } else {
                        // NOT LOGGED IN VIEW - SHOW SYNC ONBOARDING
                        Text(
                            text = "Sign in to synchronize your XP, streak progress, and vocabularies automatically across devices.",
                            fontSize = 12.sp,
                            color = if (isDark) DuoDarkText.copy(alpha = 0.8f) else DuoSlate,
                            lineHeight = 16.sp,
                            textAlign = TextAlign.Center
                        )

                        if (cloudAuthErrorMessage.isNotEmpty()) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = DuoOrangeDark.copy(alpha = 0.15f)),
                                modifier = Modifier.fillMaxWidth().border(1.dp, DuoOrangeDark, RoundedCornerShape(8.dp))
                            ) {
                                Text(
                                    text = cloudAuthErrorMessage,
                                    color = if (isDark) Color(0xFFFF9980) else DuoOrangeDark,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        // 1. Branded Google Sign-In Button
                        Button(
                            onClick = {
                                cloudAuthErrorMessage = ""
                                try {
                                    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
                                    val webClientId = if (resId != 0) {
                                        context.getString(resId)
                                    } else {
                                        "732252318558-u2555aeh2n7c2vvhqvb910p5jnqmhajo.apps.googleusercontent.com"
                                    }
                                    val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                                        .requestIdToken(webClientId) 
                                        .requestEmail()
                                        .build()
                                    val googleClient = GoogleSignIn.getClient(context, gso)
                                    googleClient.signOut().addOnCompleteListener {
                                        googleSignInLauncher.launch(googleClient.signInIntent)
                                    }
                                } catch (e: Exception) {
                                    cloudAuthErrorMessage = "Google Client initialization failure: ${e.message}"
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (isDark) Color.White else DuoSlate),
                            modifier = Modifier.fillMaxWidth().border(1.dp, DuoGray.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Sign in with Google",
                                    color = if (isDark) DuoSlate else Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        // OR divider
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f), color = DuoGray.copy(alpha = 0.3f))
                            Text("OR DIRECT SYNC ACCESS", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = DuoGray, modifier = Modifier.padding(horizontal = 12.dp))
                            HorizontalDivider(modifier = Modifier.weight(1f), color = DuoGray.copy(alpha = 0.3f))
                        }

                        // Guest sync bypass (Anonymous sign-in)
                        Button(
                            onClick = {
                                cloudAuthErrorMessage = ""
                                viewModel.loginAnonymouslyAndSync(
                                    onSuccess = {
                                        showCloudSyncDialog = false
                                        Toast.makeText(context, "✔️ Live Guest Cloud Link Activated!", Toast.LENGTH_SHORT).show()
                                    },
                                    onError = { err ->
                                        cloudAuthErrorMessage = err
                                    }
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DuoGreen.copy(alpha = 0.2f)),
                            modifier = Modifier.fillMaxWidth().border(1.5.dp, DuoGreen, RoundedCornerShape(12.dp)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Launch Guest Cloud Link (1-Tap)", color = if (isDark) DuoGreen else DuoGreenDark, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Email Form Section
                        Text(
                            text = if (isRegisterMode) "CREATE NEW CLOUD PROFILE" else "EMAIL PROFILE LOGIN",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = DuoGray,
                            letterSpacing = 0.8.sp
                        )

                        OutlinedTextField(
                            value = loginEmail,
                            onValueChange = { loginEmail = it },
                            label = { Text("Email Address") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DuoGreen,
                                unfocusedBorderColor = DuoGray.copy(alpha = 0.5f)
                            )
                        )

                        OutlinedTextField(
                            value = loginPassword,
                            onValueChange = { loginPassword = it },
                            label = { Text("Cloud Account Password") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DuoGreen,
                                unfocusedBorderColor = DuoGray.copy(alpha = 0.5f)
                            )
                        )

                        Button(
                            onClick = {
                                cloudAuthErrorMessage = ""
                                if (loginEmail.isBlank() || loginPassword.isBlank()) {
                                    cloudAuthErrorMessage = "Please input email and password."
                                    return@Button
                                }
                                if (isRegisterMode) {
                                    viewModel.registerAndSync(
                                        email = loginEmail,
                                        pssw = loginPassword,
                                        onSuccess = {
                                            showCloudSyncDialog = false
                                            Toast.makeText(context, "✔️ Successfully registered & synchronized!", Toast.LENGTH_SHORT).show()
                                        },
                                        onError = { err ->
                                            cloudAuthErrorMessage = err
                                        }
                                    )
                                } else {
                                    viewModel.loginWithEmail(
                                        email = loginEmail,
                                        pssw = loginPassword,
                                        onSuccess = {
                                            showCloudSyncDialog = false
                                            Toast.makeText(context, "✔️ Successfully connected & synced!", Toast.LENGTH_SHORT).show()
                                        },
                                        onError = { err ->
                                            cloudAuthErrorMessage = err
                                        }
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DuoGreen),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(if (isRegisterMode) "Register & Start Cloud Sync" else "Login & Sync Now", color = Color.White, fontWeight = FontWeight.Bold)
                        }

                        TextButton(
                            onClick = { isRegisterMode = !isRegisterMode },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                text = if (isRegisterMode) "Already have a cloud backup? Login here" else "New to cloud sync? Register profile here",
                                color = DuoBlue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray,
            shape = RoundedCornerShape(28.dp)
        )
    }
}
}
}
}


// Side Utility Drawer menu item row builder with selected highlight glow active state
@Composable
fun DrawerMenuItem(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    isSelected: Boolean = false,
    onClick: () -> Unit
) {
    val isDark = LocalThemeIsDark.current
    
    // Glowing borders & active glassmorphism surfaces
    val containerBg = if (isSelected) {
        if (isDark) color.copy(alpha = 0.15f) else com.example.ui.theme.PaletteDeepSage.copy(alpha = 0.15f)
    } else {
        Color.Transparent
    }
    
    val borderColor = if (isSelected) {
        if (isDark) color.copy(alpha = 0.6f) else com.example.ui.theme.PaletteDeepSage.copy(alpha = 0.6f)
    } else {
        Color.Transparent
    }
    
    val tintColor = if (isSelected) {
        if (isDark) color else com.example.ui.theme.PaletteDeepSage
    } else {
        if (isDark) DuoDarkText else Color(0xFF000000) // Unselected Item: Black
    }

    val iconTintColor = if (isDark) {
        tintColor
    } else {
        com.example.ui.theme.PaletteDeepSage // Icons: Deep Sage
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(containerBg)
            .border(
                width = if (isSelected) 1.5.dp else 0.dp,
                color = borderColor,
                shape = RoundedCornerShape(24.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(
                    if (isDark) {
                        if (isSelected) color.copy(alpha = 0.25f) else color.copy(alpha = 0.1f)
                    } else {
                        if (isSelected) com.example.ui.theme.PaletteDeepSage.copy(alpha = 0.2f) else com.example.ui.theme.PaletteDeepSage.copy(alpha = 0.05f)
                    },
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTintColor,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                fontSize = 13.sp,
                color = if (isSelected) tintColor else if (isDark) DuoDarkText else Color(0xFF000000)
            )
        }
        
        if (isSelected) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(if (isDark) color else com.example.ui.theme.PaletteDeepSage, CircleShape)
            )
        }
    }
}

@Composable
fun SocialLinkChip(
    name: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    isDark: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .background(
                color = if (isDark) DuoDarkBorder.copy(alpha = 0.35f) else DuoSoftGray,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable { onClick() }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = name,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = name,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) DuoDarkText else DuoSlate
            )
        }
    }
}

@Composable
fun SocialIconCircle(
    iconResId: Int,
    color: Color,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "SocialIconScale"
    )

    Box(
        modifier = Modifier
            .scale(scale)
            .size(52.dp)
            .background(
                color = color.copy(alpha = if (isDark) 0.12f else 0.08f),
                shape = CircleShape
            )
            .border(
                width = 1.5.dp,
                color = color.copy(alpha = if (isDark) 0.5f else 0.3f),
                shape = CircleShape
            )
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = iconResId),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun DrawerProfileStatItem(
    label: String,
    value: String,
    isDark: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = DuoGray,
            letterSpacing = 0.5.sp
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = if (isDark) DuoDarkText else DuoSlate
        )
    }
}


