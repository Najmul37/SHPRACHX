package com.example.viewmodel

import android.app.Application
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.database.UserStatsEntity
import com.example.data.database.VocabularyEntity
import com.example.data.database.normalizeGermanWord
import com.example.data.database.resolveCustomPracticeRange
import com.example.data.database.ConnectorEntity
import com.example.data.database.PrepositionEntity
import com.example.data.database.SentencePatternEntity
import com.example.data.database.DailyActivityEntity
import com.example.data.database.FolderEntity
import com.example.data.database.NoteEntity
import com.example.data.database.NoteBlock
import com.example.data.database.NoteSerializer
import com.example.data.database.ThemaEntity
import com.example.data.database.VocabThemaLinkEntity
import com.example.data.repository.GermanLingoRepository
import com.example.view.SmartDuplicateEngine
import com.example.view.SmartDuplicateItem
import com.example.view.SmartReviewBucket
import com.example.view.SmartWordAction
import com.example.view.ThemaCreatorEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import com.example.data.database.BackupPayload
import com.example.data.database.PracticeSessionState
import com.example.data.firebase.FirebaseService
import com.google.firebase.auth.FirebaseUser
import com.squareup.moshi.Moshi
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class SmartMixApplyReport(
    val targetThema: ThemaEntity?,
    val addedNewCount: Int,
    val linkedExistingCount: Int,
    val movedCount: Int,
    val keptBothCount: Int,
    val deletedCount: Int,
    val skippedCount: Int,
    val failures: List<String> = emptyList()
)

data class CreateThemaResult(
    val success: Boolean,
    val createdThema: ThemaEntity? = null,
    val assignedCount: Int = 0,
    val errorMessage: String? = null,
    val invalidatedIds: Set<Int> = emptySet()
)

data class RenameThemaResult(
    val success: Boolean,
    val updatedThema: ThemaEntity? = null,
    val errorMessage: String? = null
)

class GermanLingoViewModel(application: Application) : AndroidViewModel(application) {

    val firebaseService = FirebaseService(application)
    val firebaseUser: StateFlow<FirebaseUser?> = firebaseService.currentUser

    private val moshi: Moshi by lazy {
        Moshi.Builder().build()
    }

    private val repository: GermanLingoRepository
    private val archiveMutex = Mutex()
    private var tts: TextToSpeech? = null
    
    // UI Theme and Navigation State
    private val _isDarkTheme = MutableStateFlow(true)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    fun setDarkTheme(isDark: Boolean) {
        _isDarkTheme.value = isDark
        val prefs = getApplication<Application>().getSharedPreferences("GermanLingoPrefs", android.content.Context.MODE_PRIVATE)
        prefs.edit().putBoolean("is_dark_theme", isDark).apply()
    }

    private val _currentScreen = MutableStateFlow("home")
    val currentScreen: StateFlow<String> = _currentScreen.asStateFlow()

    private val _activeNoteId = MutableStateFlow<String?>(null)
    val activeNoteId: StateFlow<String?> = _activeNoteId.asStateFlow()

    fun setActiveNoteId(id: String?) {
        _activeNoteId.value = id
    }

    // Selected CEFR level filter
    private val _selectedLevel = MutableStateFlow("ALL")
    val selectedLevel: StateFlow<String> = _selectedLevel.asStateFlow()

    // Debug Mode (Spaced repetition countdown in minutes instead of days for easy demo testing)
    private val _isDebugMode = MutableStateFlow(false)
    val isDebugMode: StateFlow<Boolean> = _isDebugMode.asStateFlow()

    // Sound Effects Settings and Trigger
    private val _soundEffectsEnabled = MutableStateFlow(true)
    val soundEffectsEnabled: StateFlow<Boolean> = _soundEffectsEnabled.asStateFlow()

    // Haptic Feedback Settings and Trigger
    private val _hapticFeedbackEnabled = MutableStateFlow(true)
    val hapticFeedbackEnabled: StateFlow<Boolean> = _hapticFeedbackEnabled.asStateFlow()

    // Profile Avatar Selection
    private val _profileAvatar = MutableStateFlow("male")
    val profileAvatar: StateFlow<String> = _profileAvatar.asStateFlow()

    // Custom Smart Filtering properties for Practice Mode
    var isCustomFilteringActive by mutableStateOf(false)
    var customLevel by mutableStateOf("A1")
    var customCategory by mutableStateOf("Verb")
    var customSetNumber by mutableStateOf(1)
    var customRangeText by mutableStateOf("ALL")
    var customFilteredWords by mutableStateOf<List<VocabularyEntity>?>(null)

    // STABILITY & MEMORY LEAK DIAGNOSTICS
    val activeCoroutineCount = java.util.concurrent.atomic.AtomicInteger(0)
    private var cardsPracticedLifetime = 0

    fun launchTracked(
        context: kotlin.coroutines.CoroutineContext = kotlin.coroutines.EmptyCoroutineContext,
        block: suspend kotlinx.coroutines.CoroutineScope.() -> Unit
    ): Job {
        activeCoroutineCount.incrementAndGet()
        return viewModelScope.launch(context) {
            try {
                block()
            } finally {
                activeCoroutineCount.decrementAndGet()
            }
        }
    }

    fun logSessionProgress(
        screenName: String,
        currentIndex: Int,
        sessionSize: Int,
        wrongQueueSize: Int
    ) {
        cardsPracticedLifetime++
        val runtime = Runtime.getRuntime()
        val usedMem = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
        val maxMem = runtime.maxMemory() / (1024 * 1024)
        val freeMem = runtime.freeMemory() / (1024 * 1024)
        val coroutines = activeCoroutineCount.get()

        Log.d("STABILITY_DIAGNOSTIC", "=== SESSION DIAGNOSTIC REPORT ($screenName) ===")
        Log.d("STABILITY_DIAGNOSTIC", "Card progress: Index $currentIndex, Total session cards: $sessionSize")
        Log.d("STABILITY_DIAGNOSTIC", "Total cards practiced in VM lifetime: $cardsPracticedLifetime")
        Log.d("STABILITY_DIAGNOSTIC", "Active Coroutines tracked: $coroutines")
        Log.d("STABILITY_DIAGNOSTIC", "Memory Info: Used $usedMem MB | Free $freeMem MB | Max $maxMem MB")
        Log.d("STABILITY_DIAGNOSTIC", "Session Collections size: wrongAnswerQueue size = $wrongQueueSize, activeSessionItems size = $sessionSize")
        
        // Detect continuously growing objects or memory leaks
        if (sessionSize > 500) {
            Log.w("STABILITY_DIAGNOSTIC", "WARNING: Session collection is extremely large ($sessionSize). Memory leak or loop suspected!")
        }
        if (wrongQueueSize > 200) {
            Log.w("STABILITY_DIAGNOSTIC", "WARNING: Wrong answer queue is extremely large ($wrongQueueSize).")
        }
        if (usedMem > maxMem * 0.8) {
            Log.e("STABILITY_DIAGNOSTIC", "CRITICAL WARNING: RAM usage exceeds 80% of max heap! Triggering proactive GC.")
            System.gc()
        }
        Log.d("STABILITY_DIAGNOSTIC", "==============================================")
    }

    fun clearCustomPracticeFilters() {
        isCustomFilteringActive = false
        customFilteredWords = null
    }

    fun setupCustomPracticeFilter(
        level: String,
        category: String,
        setNumber: Int,
        rangeText: String
    ) {
        customLevel = level
        customCategory = category
        customSetNumber = setNumber
        customRangeText = rangeText

        customFilteredWords = resolveCustomPracticeRange(
            allVocab = allVocabulary.value,
            level = level,
            category = category,
            setNumber = setNumber,
            rangeText = rangeText
        )
        isCustomFilteringActive = true

        val screen = when (category) {
            "Noun" -> "practice_nouns"
            "Verb" -> "practice_verbs"
            "Adjective" -> "practice_adjectives"
            else -> "practice_others"
        }
        setScreen(screen)
    }

    // Vocabulary lists
    val allVocabulary: StateFlow<List<VocabularyEntity>>
    val filteredVocabulary: StateFlow<List<VocabularyEntity>>
    val reviewVocabulary: StateFlow<List<VocabularyEntity>>
    val userStats: StateFlow<UserStatsEntity>
    val allDailyActivity: StateFlow<List<DailyActivityEntity>>

    // Notes and folders states
    val allFolders: StateFlow<List<FolderEntity>>
    val allNotes: StateFlow<List<NoteEntity>>
    val allThemas: StateFlow<List<ThemaEntity>>
    val allVocabThemaLinks: StateFlow<List<VocabThemaLinkEntity>>
    private val smartMixMutex = Mutex()

    // Connectors state
    val allConnectors: StateFlow<List<ConnectorEntity>>

    // Prepositions state
    val allPrepositions: StateFlow<List<PrepositionEntity>>

    // Sentence Patterns state
    val allSentencePatterns: StateFlow<List<SentencePatternEntity>>

    // Deleted states for Restore
    val deletedVocabulary: StateFlow<List<VocabularyEntity>>
    val deletedConnectors: StateFlow<List<ConnectorEntity>>
    val deletedPrepositions: StateFlow<List<PrepositionEntity>>
    val deletedSentencePatterns: StateFlow<List<SentencePatternEntity>>

    // Last deleted undo markers
    val lastDeletedVocabs = MutableStateFlow<List<VocabularyEntity>>(emptyList())
    val lastDeletedConnectors = MutableStateFlow<List<ConnectorEntity>>(emptyList())
    val lastDeletedPrepositions = MutableStateFlow<List<PrepositionEntity>>(emptyList())
    val lastDeletedSentencePatterns = MutableStateFlow<List<SentencePatternEntity>>(emptyList())

    // Active Learning session state
    private val _learningDeck = MutableStateFlow<List<VocabularyEntity>>(emptyList())
    val learningDeck: StateFlow<List<VocabularyEntity>> = _learningDeck.asStateFlow()

    private val _currentLearningIndex = MutableStateFlow(0)
    val currentLearningIndex: StateFlow<Int> = _currentLearningIndex.asStateFlow()

    private val _isCardFlipped = MutableStateFlow(false)
    val isCardFlipped: StateFlow<Boolean> = _isCardFlipped.asStateFlow()

    // Sync animation state (Simulated Firebase Syncing)
    private val _syncState = MutableStateFlow("SUCCESS") // IDLE, SYNCING, SUCCESS
    val syncState: StateFlow<String> = _syncState.asStateFlow()

    // Interactive Firebase Integration Diagnostic State
    private val _diagnosticResult = MutableStateFlow(FirebaseDiagnosticResult())
    val diagnosticResult: StateFlow<FirebaseDiagnosticResult> = _diagnosticResult.asStateFlow()

    // Global Leaderboard States
    private val _userProfile = MutableStateFlow<com.example.data.firebase.LeaderboardProfile?>(null)
    val userProfile: StateFlow<com.example.data.firebase.LeaderboardProfile?> = _userProfile.asStateFlow()

    private val _leaderboardList = MutableStateFlow<List<com.example.data.firebase.LeaderboardProfile>>(emptyList())
    val leaderboardList: StateFlow<List<com.example.data.firebase.LeaderboardProfile>> = _leaderboardList.asStateFlow()

    private val _leaderboardLoading = MutableStateFlow(false)
    val leaderboardLoading: StateFlow<Boolean> = _leaderboardLoading.asStateFlow()

    private val _leaderboardErrorMessage = MutableStateFlow<String?>(null)
    val leaderboardErrorMessage: StateFlow<String?> = _leaderboardErrorMessage.asStateFlow()

    init {
        val prefs = application.getSharedPreferences("GermanLingoPrefs", android.content.Context.MODE_PRIVATE)
        _isDarkTheme.value = prefs.getBoolean("is_dark_theme", true)

        val database = AppDatabase.getDatabase(application)
        repository = GermanLingoRepository(
            database.vocabularyDao(),
            database.userStatsDao(),
            database.connectorDao(),
            database.prepositionDao(),
            database.sentencePatternDao(),
            database.dailyActivityDao(),
            database.folderDao(),
            database.noteDao(),
            database.themaDao(),
            database.vocabThemaLinkDao(),
            database
        )

        allDailyActivity = repository.allDailyActivity
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        allVocabulary = repository.allVocabulary
            .map { list -> list.filter { !it.isDeleted } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

        viewModelScope.launch {
            allVocabulary.collect { latestVocab ->
                if (isCustomFilteringActive) {
                    customFilteredWords = resolveCustomPracticeRange(
                        allVocab = latestVocab,
                        level = customLevel,
                        category = customCategory,
                        setNumber = customSetNumber,
                        rangeText = customRangeText
                    )
                }
            }
        }

        allConnectors = repository.allConnectors
            .map { list -> list.filter { !it.isDeleted } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        allPrepositions = repository.allPrepositions
            .map { list -> list.filter { !it.isDeleted } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        allSentencePatterns = repository.allSentencePatterns
            .map { list -> list.filter { !it.isDeleted } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        deletedVocabulary = repository.allVocabulary
            .map { list -> list.filter { it.isDeleted } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        deletedConnectors = repository.allConnectors
            .map { list -> list.filter { it.isDeleted } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        deletedPrepositions = repository.allPrepositions
            .map { list -> list.filter { it.isDeleted } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        deletedSentencePatterns = repository.allSentencePatterns
            .map { list -> list.filter { it.isDeleted } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        userStats = repository.userStatsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserStatsEntity())

        allFolders = repository.allFolders
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        allNotes = repository.allNotes
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        allThemas = repository.allThemas
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

        allVocabThemaLinks = repository.allVocabThemaLinks
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

        // Dynamically filter vocabulary list by selected CEFR level
        filteredVocabulary = combine(allVocabulary, _selectedLevel) { vocabList, level ->
            if (level == "ALL") vocabList else vocabList.filter { it.cefrLevel == level }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        // Periodically refresh review vocabulary list based on current time
        val ticker = flow {
            while (true) {
                emit(System.currentTimeMillis())
                kotlinx.coroutines.delay(10000) // check every 10 seconds
            }
        }
        reviewVocabulary = combine(ticker, allVocabulary) { currentTimestamp, vocabList ->
            vocabList.filter { it.isLearned && !it.isArchived && it.nextReviewTimestamp <= currentTimestamp }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        viewModelScope.launch(Dispatchers.IO) {
            // Check if user is logged in, and automatic restore from Firebase is needed (e.g. fresh reinstall)
            // This MUST be checked before populating the database with default words so vocList.size <= 2 condition can pass.
            if (firebaseService.isUserLoggedIn) {
                try {
                    val vocList = repository.allVocabulary.first()
                    if (vocList.size <= 2) {
                        Log.d("ViewModel", "Pristine database on launch, attempting auto-restore from Firestore...")
                        val cloudBackup = firebaseService.downloadBackupFromFirestore()
                        if (cloudBackup != null) {
                            performAllDataRestore(cloudBackup)
                        }
                    } else {
                        Log.d("ViewModel", "Database already populated on launch. Attempting silent cloud merge synchronization...")
                        val cloudBackup = firebaseService.downloadBackupFromFirestore()
                        if (cloudBackup != null) {
                            performAllDataRestore(cloudBackup)
                        } else {
                            triggerFirebaseSync()
                        }
                    }
                } catch (e: Exception) {
                    Log.e("ViewModel", "Launch auto-restore/sync error: ${e.message}")
                }
            }

            checkAndPopulateDatabase()
            migrateLearnedSequences()
            updateStreakAndDailyGoal()
        }


        // Cache loading and profile sync check
        viewModelScope.launch {
            firebaseService.currentUser.collect { user ->
                if (user != null && !firebaseService.isUserAnonymous) {
                    loadCachedProfileForUser(user.uid)
                    checkOnlineProfileAndSync()
                } else {
                    _userProfile.value = null
                }
            }
        }

        // Dynamically listen to stats and activities to update user profile in background
        viewModelScope.launch {
            combine(userStats, allDailyActivity) { stats, activities ->
                Pair(stats, activities)
            }.collect { (stats, activities) ->
                val currentProfile = _userProfile.value
                if (currentProfile != null) {
                    val activeDays = activities.count {
                        it.wordsLearned > 0 || it.reviewsCompleted > 0 || it.practiceSessions > 0 || it.masteredCards > 0
                    }
                    val updatedProfile = currentProfile.copy(
                        activeLearningDays = maxOf(currentProfile.activeLearningDays, activeDays),
                        xp = maxOf(currentProfile.xp, stats.xp),
                        streak = maxOf(currentProfile.streak, stats.streak)
                    )
                    
                    if (updatedProfile.activeLearningDays != currentProfile.activeLearningDays ||
                        updatedProfile.xp != currentProfile.xp ||
                        updatedProfile.streak != currentProfile.streak
                    ) {
                        cacheProfileLocally(updatedProfile)
                        
                        // If logged in and NOT guest, also sync online to Firestore
                        val uid = firebaseService.currentUserId
                        if (uid != null && uid.isNotEmpty() && !firebaseService.isUserAnonymous) {
                            try {
                                firebaseService.saveUserProfile(updatedProfile.copy(uid = uid))
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }
                    }
                }
            }
        }

        // Initialize sound effects preference
        try {
            val prefs = application.getSharedPreferences("deutsch_lingo_prefs", android.content.Context.MODE_PRIVATE)
            _soundEffectsEnabled.value = prefs.getBoolean("sound_effects_enabled", true)
            _hapticFeedbackEnabled.value = prefs.getBoolean("haptic_feedback_enabled", true)
            _profileAvatar.value = prefs.getString("profile_avatar", "male") ?: "male"
            // Pre-initialize sound manager
            com.example.audio.SoundManager.getInstance(application)
        } catch (e: Exception) {
            Log.e("ViewModel", "SoundManager init error: ${e.message}")
        }

        // Collect stats to play Level Up and Achievement Unlocked sounds reactively
        var previousStats: UserStatsEntity? = null
        viewModelScope.launch {
            userStats.collect { curr ->
                val prev = previousStats
                previousStats = curr
                if (prev != null) {
                    // Achievement unlocked check
                    checkAchievements(prev, curr)
                }
            }
        }

        // Collect vocabulary to play Level Up sound when the CEFR language level changes
        var previousLevel: String? = null
        viewModelScope.launch {
            allVocabulary.collect { vocabList ->
                val wordsLearned = vocabList.count { it.isLearned }
                val currentLevel = calculateLanguageLevel(wordsLearned)
                val prev = previousLevel
                previousLevel = currentLevel
                if (prev != null && currentLevel != prev) {
                    playSound("levelup")
                }
            }
        }
    }

    fun recordSentenceActivityLogged() {
        viewModelScope.launch(Dispatchers.IO) {
            val stats = repository.getUserStats()
            val todayStr = getTodayStr()
            
            // Streak check
            var newStreak = stats.streak
            if (stats.lastActiveDate.isEmpty()) {
                newStreak = 1
            } else if (stats.lastActiveDate == getYesterdayStr()) {
                newStreak += 1
            } else if (stats.lastActiveDate != todayStr) {
                newStreak = 1
            }
            val newLongestStreak = maxOf(newStreak, stats.longestStreak)
            
            val updatedStats = stats.copy(
                xp = stats.xp + 2,
                streak = newStreak,
                longestStreak = newLongestStreak,
                lastActiveDate = todayStr
            )
            repository.saveUserStats(updatedStats)
            // Skip sync on sentence audio play to avoid memory leaks and lag
            
            try {
                val currentActivity = repository.getDailyActivity(todayStr)
                val updatedActivity = currentActivity.copy(
                    practiceSessions = currentActivity.practiceSessions + 1
                )
                repository.saveDailyActivity(updatedActivity)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun speakGerman(text: String) {
        try {
            val cleanText = text.replace("der ", "").replace("die ", "").replace("das ", "").trim()
            val currentTts = tts
            if (currentTts == null) {
                tts = TextToSpeech(getApplication()) { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        tts?.language = Locale.GERMAN
                        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, null)
                    }
                }
            } else {
                currentTts.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, null)
            }
            if (text.split(" ").size > 2) {
                recordSentenceActivityLogged()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onCleared() {
        super.onCleared()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        try {
            com.example.audio.SoundManager.getInstance(getApplication()).release()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun setScreen(screenName: String) {
        _currentScreen.value = screenName
        if (screenName == "leaderboard") {
            refreshLeaderboard()
        }
    }

    // --- RICH NOTES & STUDY WORKSPACE ---

    fun createFolder(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val folder = FolderEntity(
                id = UUID.randomUUID().toString(),
                name = name,
                userId = firebaseService.currentUserId ?: ""
            )
            repository.insertFolder(folder)
            triggerFirebaseSync()
        }
    }

    fun renameFolder(id: String, newName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val folders = repository.getFoldersDirect()
            folders.find { it.id == id }?.let { folder ->
                val updated = folder.copy(
                    name = newName,
                    updatedAt = System.currentTimeMillis()
                )
                repository.insertFolder(updated)
                triggerFirebaseSync()
            }
        }
    }

    fun deleteFolder(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteFolderById(id)
            // Also delete all notes that belong to this folder as per standard expectations
            val notes = repository.getNotesDirect()
            notes.filter { it.folderId == id }.forEach { note ->
                repository.deleteNoteById(note.id)
            }
            triggerFirebaseSync()
        }
    }

    fun createNote(folderId: String, title: String, contentBlocks: List<NoteBlock> = emptyList()) {
        viewModelScope.launch(Dispatchers.IO) {
            val contentJson = NoteSerializer.serializeBlocks(contentBlocks)
            val note = NoteEntity(
                id = UUID.randomUUID().toString(),
                folderId = folderId,
                title = title,
                content = contentJson,
                userId = firebaseService.currentUserId ?: ""
            )
            repository.insertNote(note)
            triggerFirebaseSync()
        }
    }

    fun updateNote(id: String, title: String, blocks: List<NoteBlock>) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.getNoteById(id)?.let { note ->
                val contentJson = NoteSerializer.serializeBlocks(blocks)
                val updated = note.copy(
                    title = title,
                    content = contentJson,
                    updatedAt = System.currentTimeMillis()
                )
                repository.insertNote(updated)
                triggerFirebaseSync()
            }
        }
    }

    fun deleteNote(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteNoteById(id)
            triggerFirebaseSync()
        }
    }

    fun toggleNotePinned(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.getNoteById(id)?.let { note ->
                val updated = note.copy(
                    isPinned = !note.isPinned,
                    updatedAt = System.currentTimeMillis()
                )
                repository.insertNote(updated)
                triggerFirebaseSync()
            }
        }
    }

    fun toggleNoteFavorite(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.getNoteById(id)?.let { note ->
                val updated = note.copy(
                    isFavorite = !note.isFavorite,
                    updatedAt = System.currentTimeMillis()
                )
                repository.insertNote(updated)
                triggerFirebaseSync()
            }
        }
    }

    // ----------------------------------------------------
    // ONLINE LEADERBOARD & PROFILE LOGIC
    // ----------------------------------------------------
    // PHASE 8: Profile metadata storage & helper functions
    fun getExistingUsername(): String {
        val prefs = getApplication<Application>().getSharedPreferences("deutsch_lingo_prefs", android.content.Context.MODE_PRIVATE)
        val globalUsername = prefs.getString("profile_username", "") ?: ""
        if (globalUsername.isNotEmpty()) return globalUsername

        val uid = firebaseService.currentUserId ?: ""
        if (uid.isNotEmpty()) {
            val uidUsername = prefs.getString("profile_${uid}_username", "") ?: ""
            if (uidUsername.isNotEmpty()) {
                prefs.edit().putString("profile_username", uidUsername).apply()
                return uidUsername
            }
        }

        val allPrefs = prefs.all
        for ((key, value) in allPrefs) {
            if (key.endsWith("_username") && value is String && value.isNotEmpty()) {
                prefs.edit().putString("profile_username", value).apply()
                return value
            }
        }
        return ""
    }

    fun getExistingMemberSince(): String {
        val prefs = getApplication<Application>().getSharedPreferences("deutsch_lingo_prefs", android.content.Context.MODE_PRIVATE)
        val globalMemberSince = prefs.getString("profile_member_since", "") ?: ""
        if (globalMemberSince.isNotEmpty()) return globalMemberSince

        val uid = firebaseService.currentUserId ?: ""
        if (uid.isNotEmpty()) {
            val createdAt = prefs.getLong("profile_${uid}_created_at", 0L)
            if (createdAt > 0L) {
                val dateStr = java.text.SimpleDateFormat("dd MMMM yyyy", java.util.Locale.US).format(java.util.Date(createdAt))
                prefs.edit().putString("profile_member_since", dateStr).apply()
                return dateStr
            }
        }

        val allPrefs = prefs.all
        for ((key, value) in allPrefs) {
            if (key.endsWith("_created_at") && value is Long && value > 0L) {
                val dateStr = java.text.SimpleDateFormat("dd MMMM yyyy", java.util.Locale.US).format(java.util.Date(value))
                prefs.edit().putString("profile_member_since", dateStr).apply()
                return dateStr
            }
        }
        return ""
    }

    fun getExistingCountry(): String {
        val prefs = getApplication<Application>().getSharedPreferences("deutsch_lingo_prefs", android.content.Context.MODE_PRIVATE)
        val globalCountry = prefs.getString("profile_country", "") ?: ""
        if (globalCountry.isNotEmpty()) return globalCountry

        val uid = firebaseService.currentUserId ?: ""
        if (uid.isNotEmpty()) {
            val uidCountry = prefs.getString("profile_${uid}_country", "") ?: ""
            if (uidCountry.isNotEmpty()) {
                prefs.edit().putString("profile_country", uidCountry).apply()
                return uidCountry
            }
        }
        return "Global"
    }

    fun saveProfileMetadata(username: String) {
        val prefs = getApplication<Application>().getSharedPreferences("deutsch_lingo_prefs", android.content.Context.MODE_PRIVATE)
        val formatter = java.text.SimpleDateFormat("dd MMMM yyyy", java.util.Locale.US)
        val currentDateStr = formatter.format(java.util.Date())

        val existingMemberSince = prefs.getString("profile_member_since", "") ?: ""
        val finalMemberSince = if (existingMemberSince.isNotEmpty()) existingMemberSince else currentDateStr

        prefs.edit().apply {
            putString("profile_username", username.trim())
            putString("profile_member_since", finalMemberSince)
            putBoolean("onboarding_completed", true)
            apply()
        }

        val uid = firebaseService.currentUserId ?: ""
        if (uid.isNotEmpty()) {
            prefs.edit().apply {
                putString("profile_${uid}_username", username.trim())
                putLong("profile_${uid}_created_at", System.currentTimeMillis())
                apply()
            }
        }
    }

    fun getProfileAvatar(): String {
        return _profileAvatar.value
    }

    fun setProfileAvatar(avatar: String) {
        val prefs = getApplication<Application>().getSharedPreferences("deutsch_lingo_prefs", android.content.Context.MODE_PRIVATE)
        prefs.edit().putString("profile_avatar", avatar).apply()
        _profileAvatar.value = avatar
    }

    fun setProfileDetails(username: String, country: String, avatar: String) {
        val prefs = getApplication<Application>().getSharedPreferences("deutsch_lingo_prefs", android.content.Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString("profile_username", username.trim())
            putString("profile_country", country.trim())
            putString("profile_avatar", avatar)
            apply()
        }
        _profileAvatar.value = avatar

        viewModelScope.launch {
            try {
                val uid = firebaseService.currentUserId ?: ""
                if (uid.isNotEmpty()) {
                    val stats = repository.getUserStats() ?: UserStatsEntity()
                    val flag = getFlagEmoji(country)
                    val currentActiveDays = calculateActiveLearningDaysLocal()
                    
                    val profile = com.example.data.firebase.LeaderboardProfile(
                        uid = uid,
                        fullName = username.trim(),
                        username = username.trim(),
                        country = country.trim(),
                        countryFlag = flag,
                        activeLearningDays = currentActiveDays,
                        xp = stats.xp,
                        streak = stats.streak,
                        profileCreatedAt = System.currentTimeMillis()
                    )
                    firebaseService.saveUserProfile(profile)
                    cacheProfileLocally(profile)
                    refreshLeaderboard()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun calculateActiveLearningDaysLocal(): Int {
        return allDailyActivity.value.count {
            it.wordsLearned > 0 || it.reviewsCompleted > 0 || it.practiceSessions > 0 || it.masteredCards > 0
        }
    }

    fun loadCachedProfileForUser(uid: String) {
        if (uid.isEmpty()) {
            _userProfile.value = null
            return
        }
        val prefs = getApplication<Application>().getSharedPreferences("deutsch_lingo_prefs", android.content.Context.MODE_PRIVATE)
        val usernameKey = "profile_${uid}_username"
        val username = prefs.getString(usernameKey, "") ?: ""
        if (username.isNotEmpty()) {
            val cachedActiveDays = prefs.getInt("profile_${uid}_active_days", 0)
            val currentActiveDays = calculateActiveLearningDaysLocal()
            val finalActiveDays = maxOf(cachedActiveDays, currentActiveDays)

            val cachedXp = prefs.getInt("profile_${uid}_xp", 0)
            val currentXp = userStats.value.xp
            val finalXp = maxOf(cachedXp, currentXp)

            val cachedStreak = prefs.getInt("profile_${uid}_streak", 0)
            val currentStreak = userStats.value.streak
            val finalStreak = maxOf(cachedStreak, currentStreak)

            val profileObj = com.example.data.firebase.LeaderboardProfile(
                uid = uid,
                fullName = prefs.getString("profile_${uid}_full_name", "") ?: "",
                username = username,
                country = prefs.getString("profile_${uid}_country", "") ?: "",
                countryFlag = prefs.getString("profile_${uid}_country_flag", "") ?: "",
                activeLearningDays = finalActiveDays,
                xp = finalXp,
                streak = finalStreak,
                profileCreatedAt = prefs.getLong("profile_${uid}_created_at", 0L)
            )
            _userProfile.value = profileObj
            cacheProfileLocally(profileObj)
        } else {
            _userProfile.value = null
        }
    }

    fun loadCachedProfile() {
        val uid = firebaseService.currentUserId ?: ""
        loadCachedProfileForUser(uid)
    }

    fun cacheProfileLocally(profile: com.example.data.firebase.LeaderboardProfile) {
        val uid = profile.uid
        if (uid.isEmpty()) return
        val prefs = getApplication<Application>().getSharedPreferences("deutsch_lingo_prefs", android.content.Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString("profile_${uid}_uid", uid)
            putString("profile_${uid}_full_name", profile.fullName)
            putString("profile_${uid}_username", profile.username)
            putString("profile_${uid}_country", profile.country)
            putString("profile_${uid}_country_flag", profile.countryFlag)
            putInt("profile_${uid}_active_days", profile.activeLearningDays)
            putInt("profile_${uid}_xp", profile.xp)
            putInt("profile_${uid}_streak", profile.streak)
            putLong("profile_${uid}_created_at", profile.profileCreatedAt)
            apply()
        }
        _userProfile.value = profile
    }

    fun checkOnlineProfileAndSync() {
        val uid = firebaseService.currentUserId ?: return
        if (firebaseService.isUserAnonymous) {
            _userProfile.value = null
            return
        }
        viewModelScope.launch {
            try {
                val onlineProfile = firebaseService.getUserProfile(uid)
                if (onlineProfile != null) {
                    val currentActiveDays = calculateActiveLearningDaysLocal()
                    val stats = repository.getUserStats()
                    
                    val finalActiveDays = maxOf(onlineProfile.activeLearningDays, currentActiveDays)
                    val finalXp = maxOf(onlineProfile.xp, stats.xp)
                    val finalStreak = maxOf(onlineProfile.streak, stats.streak)

                    val mergedProfile = onlineProfile.copy(
                        uid = uid,
                        activeLearningDays = finalActiveDays,
                        xp = finalXp,
                        streak = finalStreak
                    )
                    
                    cacheProfileLocally(mergedProfile)
                    
                    if (onlineProfile.activeLearningDays != finalActiveDays || onlineProfile.xp != finalXp || onlineProfile.streak != finalStreak) {
                        firebaseService.saveUserProfile(mergedProfile)
                    }
                } else {
                    val localProfObj = _userProfile.value
                    if (localProfObj != null && localProfObj.uid == uid) {
                        val finalActiveDays = calculateActiveLearningDaysLocal()
                        val stats = repository.getUserStats()
                        val finalProfile = localProfObj.copy(
                            uid = uid,
                            activeLearningDays = maxOf(localProfObj.activeLearningDays, finalActiveDays),
                            xp = maxOf(localProfObj.xp, stats.xp),
                            streak = maxOf(localProfObj.streak, stats.streak)
                        )
                        firebaseService.saveUserProfile(finalProfile)
                        cacheProfileLocally(finalProfile)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun createOrUpdateProfile(fullName: String, username: String, country: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        val uid = firebaseService.currentUserId
        if (uid == null) {
            onError("Please sign in or trigger Guest Sync to join the leaderboard")
            return
        }
        viewModelScope.launch {
            try {
                val isUnique = firebaseService.isUsernameUnique(username, uid)
                if (!isUnique) {
                    onError("Username '$username' is already taken. Please choose another one.")
                    return@launch
                }
                
                val flag = getFlagEmoji(country)
                val currentActiveDays = calculateActiveLearningDaysLocal()
                val stats = repository.getUserStats()
                
                val profile = com.example.data.firebase.LeaderboardProfile(
                    uid = uid,
                    fullName = fullName.trim(),
                    username = username.trim(),
                    country = country.trim(),
                    countryFlag = flag,
                    activeLearningDays = currentActiveDays,
                    xp = stats.xp,
                    streak = stats.streak,
                    profileCreatedAt = System.currentTimeMillis()
                )
                
                firebaseService.saveUserProfile(profile)
                cacheProfileLocally(profile)
                onSuccess()
                refreshLeaderboard()
            } catch (e: Exception) {
                e.printStackTrace()
                onError(e.message ?: "Failed to submit profile details")
            }
        }
    }

    fun refreshLeaderboard() {
        viewModelScope.launch {
            _leaderboardLoading.value = true
            _leaderboardErrorMessage.value = null
            try {
                // If logged in, first sync their own stats so they appear updated on the board!
                val uid = firebaseService.currentUserId
                if (uid != null) {
                    val currentActiveDays = calculateActiveLearningDaysLocal()
                    val stats = repository.getUserStats()
                    firebaseService.updateLeaderboardStats(uid, currentActiveDays, stats.xp, stats.streak)
                    
                    // Also refresh local profile cache values
                    val currentProfile = _userProfile.value
                    if (currentProfile != null) {
                        _userProfile.value = currentProfile.copy(
                            activeLearningDays = currentActiveDays,
                            xp = stats.xp,
                            streak = stats.streak
                        )
                    }
                }
                
                val list = firebaseService.fetchLeaderboard()
                _leaderboardList.value = list
            } catch (e: Exception) {
                e.printStackTrace()
                _leaderboardErrorMessage.value = e.message ?: "Could not load leaderboard"
            } finally {
                _leaderboardLoading.value = false
            }
        }
    }

    fun getFlagEmoji(countryName: String): String {
        val clean = countryName.trim().lowercase()
        val map = mapOf(
            "germany" to "🇩🇪", "deutschland" to "🇩🇪",
            "bangladesh" to "🇧🇩", "bd" to "🇧🇩",
            "united states" to "🇺🇸", "usa" to "🇺🇸", "us" to "🇺🇸", "america" to "🇺🇸",
            "united kingdom" to "🇬🇧", "uk" to "🇬🇧", "gb" to "🇬🇧", "england" to "🇬🇧",
            "india" to "🇮🇳", "in" to "🇮🇳",
            "pakistan" to "🇵🇰", "pk" to "🇵🇰",
            "canada" to "🇨🇦", "ca" to "🇨🇦",
            "australia" to "🇦🇺", "au" to "🇦🇺",
            "france" to "🇫🇷", "fr" to "🇫🇷",
            "spain" to "🇪🇸", "es" to "🇪🇸",
            "italy" to "🇮🇹", "it" to "🇮🇹",
            "brazil" to "🇧🇷", "br" to "🇧🇷",
            "mexico" to "🇲🇽", "mx" to "🇲🇽",
            "japan" to "🇯🇵", "jp" to "🇯🇵",
            "china" to "🇨🇳", "cn" to "🇨🇳",
            "russia" to "🇷🇺", "ru" to "🇷🇺",
            "netherlands" to "🇳🇱", "nl" to "🇳🇱",
            "switzerland" to "🇨🇭", "ch" to "🇨🇭",
            "austria" to "🇦🇹", "at" to "🇦🇹",
            "saudi arabia" to "🇸🇦", "sa" to "🇸🇦",
            "nepal" to "🇳🇵", "np" to "🇳🇵",
            "nigeria" to "🇳🇬", "ng" to "🇳🇬",
            "vietnam" to "🇻🇳", "vn" to "🇻🇳",
            "singapore" to "🇸🇬", "sg" to "🇸🇬",
            "indonesia" to "🇮🇩", "id" to "🇮🇩",
            "philippines" to "🇵🇭", "ph" to "🇵🇭",
            "malaysia" to "🇲🇾", "my" to "🇲🇾",
            "poland" to "🇵🇱", "pl" to "🇵🇱",
            "turkey" to "🇹🇷", "tr" to "🇹🇷",
            "egypt" to "🇪🇬", "eg" to "🇪🇬",
            "south africa" to "🇿🇦", "za" to "🇿🇦",
            "argentina" to "🇦🇷", "ar" to "🇦🇷"
        )
        for ((key, emoji) in map) {
            if (clean == key || clean.contains(key)) {
                return emoji
            }
        }
        if (clean.length == 2) {
            try {
                val firstChar = Character.codePointAt(clean, 0) - 0x41 + 0x1F1E6
                val secondChar = Character.codePointAt(clean, 1) - 0x41 + 0x1F1E6
                return String(Character.toChars(firstChar)) + String(Character.toChars(secondChar))
            } catch (e: Exception) {
                // Ignore fallback
            }
        }
        return "🌐"
    }

    val managerSearchQuery = MutableStateFlow("")
    val editingVocabFromDuplicate = MutableStateFlow<VocabularyEntity?>(null)

    fun setLevel(level: String) {
        _selectedLevel.value = level
    }

    fun toggleDebugMode(enabled: Boolean) {
        _isDebugMode.value = enabled
    }

    fun toggleSoundEffects(enabled: Boolean) {
        _soundEffectsEnabled.value = enabled
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = getApplication<Application>().getSharedPreferences("deutsch_lingo_prefs", android.content.Context.MODE_PRIVATE)
            prefs.edit().putBoolean("sound_effects_enabled", enabled).apply()
        }
    }

    fun toggleHapticFeedback(enabled: Boolean) {
        _hapticFeedbackEnabled.value = enabled
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = getApplication<Application>().getSharedPreferences("deutsch_lingo_prefs", android.content.Context.MODE_PRIVATE)
            prefs.edit().putBoolean("haptic_feedback_enabled", enabled).apply()
        }
    }

    fun triggerHapticFeedback() {
        if (_hapticFeedbackEnabled.value) {
            try {
                val vibrator = getApplication<Application>().getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                if (vibrator != null && vibrator.hasVibrator()) {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                        vibrator.vibrate(android.os.VibrationEffect.createOneShot(45, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator.vibrate(45)
                    }
                }
            } catch (e: Exception) {
                Log.e("ViewModel", "Haptic feedback error: ${e.message}")
            }
        }
    }

    fun playSound(name: String) {
        if (name == "wrong") {
            triggerHapticFeedback()
            return
        }
        if (_soundEffectsEnabled.value) {
            try {
                com.example.audio.SoundManager.getInstance(getApplication()).playSound(name)
            } catch (e: Exception) {
                Log.e("ViewModel", "playSound error: ${e.message}")
            }
        }
    }

    private fun checkAchievements(prev: UserStatsEntity, curr: UserStatsEntity) {
        val newlyUnlocked = mutableListOf<String>()
        val prefs = getApplication<Application>().getSharedPreferences("deutsch_lingo_prefs", android.content.Context.MODE_PRIVATE)
        val unlockedSet = prefs.getStringSet("unlocked_achievements", emptySet())?.toMutableSet() ?: mutableSetOf()
        
        fun tryUnlock(id: String, condition: Boolean) {
            if (condition && !unlockedSet.contains(id)) {
                unlockedSet.add(id)
                newlyUnlocked.add(id)
            }
        }
        
        // XP Milestones
        tryUnlock("xp_10", curr.xp >= 10)
        tryUnlock("xp_50", curr.xp >= 50)
        tryUnlock("xp_100", curr.xp >= 100)
        tryUnlock("xp_250", curr.xp >= 250)
        tryUnlock("xp_500", curr.xp >= 500)
        tryUnlock("xp_1000", curr.xp >= 1000)
        
        // Streak Milestones
        tryUnlock("streak_2", curr.streak >= 2)
        tryUnlock("streak_3", curr.streak >= 3)
        tryUnlock("streak_5", curr.streak >= 5)
        tryUnlock("streak_10", curr.streak >= 10)
        
        if (newlyUnlocked.isNotEmpty()) {
            prefs.edit().putStringSet("unlocked_achievements", unlockedSet).apply()
            playSound("achievement")
        }
    }

    fun setDailyGoal(goal: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val stats = repository.getUserStats()
            repository.saveUserStats(stats.copy(dailyGoal = goal))
            triggerFirebaseSync()
        }
    }

    // Prepare Flashcards for a learning lesson with the required distribution
    fun startLearningSession(limit: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val unlearned = repository.getUnlearnedVocabulary(_selectedLevel.value)
            if (unlearned.isEmpty()) {
                _learningDeck.value = emptyList()
                setScreen("learn")
                return@launch
            }
            
            val nouns = unlearned.filter { it.partOfSpeech.equals("Noun", ignoreCase = true) }.shuffled()
            val verbs = unlearned.filter { it.partOfSpeech.equals("Verb", ignoreCase = true) }.shuffled()
            val adjectives = unlearned.filter { it.partOfSpeech.equals("Adjective", ignoreCase = true) }.shuffled()
            val others = unlearned.filter {
                !it.partOfSpeech.equals("Noun", ignoreCase = true) &&
                !it.partOfSpeech.equals("Verb", ignoreCase = true) &&
                !it.partOfSpeech.equals("Adjective", ignoreCase = true)
            }.shuffled()

            val targetNoun = kotlin.math.round(limit * 0.40).toInt().coerceAtLeast(1)
            val targetVerb = kotlin.math.round(limit * 0.30).toInt().coerceAtLeast(1)
            val targetAdj = kotlin.math.round(limit * 0.20).toInt().coerceAtLeast(1)
            val targetOther = (limit - targetNoun - targetVerb - targetAdj).coerceAtLeast(1)

            val pickedNouns = nouns.take(targetNoun)
            val pickedVerbs = verbs.take(targetVerb)
            val pickedAdjs = adjectives.take(targetAdj)
            val pickedOthers = others.take(targetOther)

            val combined = (pickedNouns + pickedVerbs + pickedAdjs + pickedOthers).distinctBy { it.id }
            
            // Backfill with other unlearned words if there are any vacancies
            val pickedIds = combined.map { it.id }.toSet()
            val extraUnlearned = unlearned.filterNot { pickedIds.contains(it.id) }.shuffled()
            
            val finalDeck = (combined + extraUnlearned).take(minOf(unlearned.size, limit))

            _learningDeck.value = finalDeck
            _currentLearningIndex.value = 0
            _isCardFlipped.value = false
            setScreen("learn")
        }
    }

    // Flip the active learning card
    fun flipCard() {
        _isCardFlipped.value = !_isCardFlipped.value
    }

    // Go to next learning card (on swipe)
    fun nextLearningCard() {
        if (_currentLearningIndex.value < _learningDeck.value.size - 1) {
            _isCardFlipped.value = false
            _currentLearningIndex.value += 1
        }
    }

    // Go to previous learning card (on swipe)
    fun previousLearningCard() {
        if (_currentLearningIndex.value > 0) {
            _isCardFlipped.value = false
            _currentLearningIndex.value -= 1
        }
    }

    fun setCurrentLearningIndex(index: Int) {
        _currentLearningIndex.value = index
    }

    fun revertDatabaseState(
        vocab: VocabularyEntity,
        userStats: com.example.data.database.UserStatsEntity,
        dailyActivity: DailyActivityEntity?
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val masterVocab = repository.getVocabularyById(vocab.id) ?: vocab
            val restoredVocab = masterVocab.copy(
                isLearned = vocab.isLearned,
                lastLearnedTimestamp = vocab.lastLearnedTimestamp,
                nextReviewTimestamp = vocab.nextReviewTimestamp,
                difficultyRating = vocab.difficultyRating,
                isConfused = vocab.isConfused,
                easyStreak = vocab.easyStreak,
                memoryStrength = vocab.memoryStrength,
                srsState = vocab.srsState,
                nextReview = vocab.nextReview,
                reviewHistory = vocab.reviewHistory,
                lastReviewedAt = vocab.lastReviewedAt,
                intervalDays = vocab.intervalDays,
                isArchived = vocab.isArchived
            )
            repository.updateVocabularyWord(restoredVocab)
            repository.saveUserStats(userStats)
            if (dailyActivity != null) {
                repository.saveDailyActivity(dailyActivity)
            }
            triggerFirebaseSync()
        }
    }

    // New lightweight SRS update calculation helper
    private fun calculateSrsUpdate(vocab: VocabularyEntity, difficulty: String): VocabularyEntity {
        return try {
            val now = System.currentTimeMillis()
            val isDebug = _isDebugMode.value
            
            // Map ratings safely
            val cleanRating = when (difficulty.lowercase().trim()) {
                "confused", "again" -> "Again"
                "hard" -> "Hard"
                "medium", "good" -> "Good"
                "easy" -> "Easy"
                else -> "Good"
            }
            
            val intervalMs = if (isDebug) {
                // scaled in minutes for debug mode
                when (cleanRating) {
                    "Again" -> 5 * 60 * 1000L  // 5 minutes
                    "Hard" -> 1L * 60 * 1000L  // 1 minute
                    "Good" -> 3L * 60 * 1000L  // 3 minutes
                    "Easy" -> 7L * 60 * 1000L  // 7 minutes
                    else -> 3L * 60 * 1000L
                }
            } else {
                // standard days in milliseconds
                when (cleanRating) {
                    "Again" -> 5 * 60 * 1000L               // 5 minutes
                    "Hard" -> 1L * 24 * 60 * 60 * 1000L     // 1 day
                    "Good" -> 3L * 24 * 60 * 60 * 1000L     // 3 days
                    "Easy" -> 7L * 24 * 60 * 60 * 1000L     // 7 days
                    else -> 3L * 24 * 60 * 60 * 1000L
                }
            }
            
            val calculatedNextReview = now + intervalMs
            val intervalDays = when (cleanRating) {
                "Again" -> 0
                "Hard" -> 1
                "Good" -> 3
                "Easy" -> 7
                else -> 3
            }
            
            val currentStrength = vocab.memoryStrength ?: 0.0
            val newStrength = when (cleanRating) {
                "Again" -> maxOf(0.0, currentStrength - 1.0)
                "Hard" -> currentStrength + 0.5
                "Good" -> currentStrength + 1.0
                "Easy" -> currentStrength + 2.0
                else -> currentStrength
            }
            
            val prevHistory = vocab.reviewHistory ?: ""
            val nextHistory = if (prevHistory.isEmpty()) "$cleanRating@$now" else "$prevHistory,$cleanRating@$now"
            val state = when (cleanRating) {
                "Again" -> "learning"
                "Hard" -> "review"
                "Good" -> "review"
                "Easy" -> "mastered"
                else -> "learning"
            }
            
            vocab.copy(
                nextReview = calculatedNextReview,
                nextReviewTimestamp = calculatedNextReview, // backward compatibility
                memoryStrength = newStrength,
                reviewHistory = nextHistory,
                intervalDays = intervalDays,
                srsState = state,
                lastReviewedAt = now
            )
        } catch (e: Exception) {
            Log.e("SRS_CALCULATION", "Error calculating SRS update: ${e.message}", e)
            vocab
        }
    }

    // Advance to next card or end session
    fun recordWordRating(vocab: VocabularyEntity, difficulty: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val stats = repository.getUserStats()
                val todayStr = getTodayStr()
                val masterVocab = repository.getVocabularyById(vocab.id) ?: vocab
                
                // Spaced repetition schedule based on difficulty rating
                val daysMultiplier = if (_isDebugMode.value) {
                    when (difficulty) {
                        "confused" -> 30 * 1000L
                        "hard" -> 1 * 60 * 1000L
                        "medium" -> 3 * 60 * 1000L
                        "easy" -> 5 * 60 * 1000L
                        else -> 1 * 60 * 1000L
                    }
                } else {
                    when (difficulty) {
                        "confused" -> 15L * 60 * 1000L
                        "hard" -> 3L * 24 * 60 * 60 * 1000L
                        "medium" -> 7L * 24 * 60 * 60 * 1000L
                        "easy" -> 15L * 24 * 60 * 60 * 1000L
                        else -> 3L * 24 * 60 * 60 * 1000L
                    }
                }

                val nextReview = System.currentTimeMillis() + daysMultiplier

                val wasConfused = masterVocab.isConfused
                val newEasyStreak = if (difficulty == "easy") {
                    if (wasConfused) masterVocab.easyStreak + 1 else 0
                } else if (difficulty == "confused") {
                    0
                } else {
                    masterVocab.easyStreak
                }
                val shouldRemoveConfused = wasConfused && newEasyStreak >= 3
                val newIsConfused = if (difficulty == "confused") {
                    true
                } else if (shouldRemoveConfused) {
                    false
                } else {
                    masterVocab.isConfused
                }

                // First calculate optional SRS attributes safely
                var updatedWord = calculateSrsUpdate(masterVocab, difficulty)

                updatedWord = updatedWord.copy(
                    isLearned = true,
                    lastLearnedTimestamp = System.currentTimeMillis(),
                    nextReviewTimestamp = nextReview,
                    difficultyRating = difficulty,
                    isConfused = newIsConfused,
                    easyStreak = if (shouldRemoveConfused) 0 else newEasyStreak
                )
                repository.updateVocabularyWord(updatedWord)

                val xpGain = 10
                val isMastered = difficulty == "easy"
                
                var newStreak = stats.streak
                if (stats.lastActiveDate.isEmpty()) {
                    newStreak = 1
                } else if (stats.lastActiveDate == getYesterdayStr()) {
                    newStreak += 1
                } else if (stats.lastActiveDate != todayStr) {
                    newStreak = 1
                }
                val newLongestStreak = maxOf(newStreak, stats.longestStreak)

                val currentWordLearnedCount = if (stats.lastActiveDate == todayStr) {
                    stats.wordsLearnedToday + 1
                } else {
                    1
                }

                val updatedStats = stats.copy(
                    xp = stats.xp + xpGain,
                    wordsLearnedToday = currentWordLearnedCount,
                    streak = newStreak,
                    longestStreak = newLongestStreak,
                    lastActiveDate = todayStr
                )
                repository.saveUserStats(updatedStats)
                try {
                    triggerFirebaseSync()
                } catch (e: Exception) {
                    Log.e("FirebaseSync", "Firebase sync minor issue: ${e.message}")
                }

                try {
                    val currentActivity = repository.getDailyActivity(todayStr)
                    val updatedActivity = currentActivity.copy(
                        wordsLearned = currentActivity.wordsLearned + 1,
                        masteredCards = currentActivity.masteredCards + (if (isMastered) 1 else 0)
                    )
                    repository.saveDailyActivity(updatedActivity)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            } catch (e: Exception) {
                Log.e("RecordWordRating", "Safety wrapper block caught error: ${e.message}", e)
            } finally {
                // Proceed in deck safely
                if (_currentLearningIndex.value < _learningDeck.value.size - 1) {
                    _isCardFlipped.value = false
                    _currentLearningIndex.value += 1
                } else {
                    _learningDeck.value = emptyList()
                    setScreen("home")
                }
            }
        }
    }

    // Practice Mode rating helper
    fun recordPracticeRating(vocab: VocabularyEntity, difficulty: String) {
        launchTracked(Dispatchers.IO) {
            try {
                val stats = repository.getUserStats()
                val todayStr = getTodayStr()
                val masterVocab = repository.getVocabularyById(vocab.id) ?: vocab
                
                // Spaced repetition schedule based on difficulty rating
                val daysMultiplier = if (_isDebugMode.value) {
                    when (difficulty) {
                        "confused" -> 30 * 1000L
                        "hard" -> 1 * 60 * 1000L
                        "medium" -> 3 * 60 * 1000L
                        "easy" -> 5 * 60 * 1000L
                        else -> 1 * 60 * 1000L
                    }
                } else {
                    when (difficulty) {
                        "confused" -> 15L * 60 * 1000L
                        "hard" -> 3L * 24 * 60 * 60 * 1000L
                        "medium" -> 7L * 24 * 60 * 60 * 1000L
                        "easy" -> 15L * 24 * 60 * 60 * 1000L
                        else -> 3L * 24 * 60 * 60 * 1000L
                    }
                }

                val nextReview = System.currentTimeMillis() + daysMultiplier

                val wasConfused = masterVocab.isConfused
                val newEasyStreak = if (difficulty == "easy") {
                    if (wasConfused) masterVocab.easyStreak + 1 else 0
                } else if (difficulty == "confused") {
                    0
                } else {
                    masterVocab.easyStreak
                }
                val shouldRemoveConfused = wasConfused && newEasyStreak >= 3
                val newIsConfused = if (difficulty == "confused") {
                    true
                } else if (shouldRemoveConfused) {
                    false
                } else {
                    masterVocab.isConfused
                }

                // First calculate optional SRS attributes safely
                var updatedWord = calculateSrsUpdate(masterVocab, difficulty)

                updatedWord = updatedWord.copy(
                    isLearned = true,
                    lastLearnedTimestamp = System.currentTimeMillis(),
                    nextReviewTimestamp = nextReview,
                    difficultyRating = difficulty,
                    isConfused = newIsConfused,
                    easyStreak = if (shouldRemoveConfused) 0 else newEasyStreak
                )
                repository.updateVocabularyWord(updatedWord)

                val xpGain = 10
                val isMastered = difficulty == "easy"
                
                var newStreak = stats.streak
                if (stats.lastActiveDate.isEmpty()) {
                    newStreak = 1
                } else if (stats.lastActiveDate == getYesterdayStr()) {
                    newStreak += 1
                } else if (stats.lastActiveDate != todayStr) {
                    newStreak = 1
                }
                val newLongestStreak = maxOf(newStreak, stats.longestStreak)

                val currentWordLearnedCount = if (stats.lastActiveDate == todayStr) {
                    stats.wordsLearnedToday + 1
                } else {
                    1
                }

                val updatedStats = stats.copy(
                    xp = stats.xp + xpGain,
                    wordsLearnedToday = currentWordLearnedCount,
                    streak = newStreak,
                    longestStreak = newLongestStreak,
                    lastActiveDate = todayStr
                )
                repository.saveUserStats(updatedStats)

                // Skip full database export & network upload (triggerFirebaseSync) on every card during active session to prevent freeze/crashes.
                // Progress is already saved to local SQLite Room database, and sync will happen at the end of the session.

                try {
                    val currentActivity = repository.getDailyActivity(todayStr)
                    val updatedActivity = currentActivity.copy(
                        practiceSessions = currentActivity.practiceSessions + 1,
                        masteredCards = currentActivity.masteredCards + (if (isMastered) 1 else 0)
                    )
                    repository.saveDailyActivity(updatedActivity)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            } catch (e: Exception) {
                Log.e("recordPracticeRating", "Error in recordPracticeRating safety block: ${e.message}", e)
            }
        }
    }

    // Keep Revision Screen active card flipping
    fun rateRevisionWord(vocab: VocabularyEntity, difficulty: String) {
        launchTracked(Dispatchers.IO) {
            try {
                val stats = repository.getUserStats()
                val masterVocab = repository.getVocabularyById(vocab.id) ?: vocab
                
                val daysMultiplier = if (_isDebugMode.value) {
                    when (difficulty) {
                        "confused" -> 30 * 1000L
                        "hard" -> 1 * 60 * 1000L
                        "medium" -> 3 * 60 * 1000L
                        "easy" -> 5 * 60 * 1000L
                        else -> 1 * 60 * 1000L
                    }
                } else {
                    when (difficulty) {
                        "confused" -> 15L * 60 * 1000L
                        "hard" -> 3L * 24 * 60 * 60 * 1000L
                        "medium" -> 7L * 24 * 60 * 60 * 1000L
                        "easy" -> 15L * 24 * 60 * 60 * 1000L
                        else -> 3L * 24 * 60 * 60 * 1000L
                    }
                }

                val nextReview = System.currentTimeMillis() + daysMultiplier

                val wasConfused = masterVocab.isConfused
                val newEasyStreak = if (difficulty == "easy") {
                    if (wasConfused) masterVocab.easyStreak + 1 else 0
                } else if (difficulty == "confused") {
                    0
                } else {
                    masterVocab.easyStreak
                }
                val shouldRemoveConfused = wasConfused && newEasyStreak >= 3
                val newIsConfused = if (difficulty == "confused") {
                    true
                } else if (shouldRemoveConfused) {
                    false
                } else {
                    masterVocab.isConfused
                }

                // First calculate optional SRS attributes safely
                var updatedWord = calculateSrsUpdate(masterVocab, difficulty)

                updatedWord = updatedWord.copy(
                    nextReviewTimestamp = nextReview,
                    difficultyRating = difficulty,
                    isConfused = newIsConfused,
                    easyStreak = if (shouldRemoveConfused) 0 else newEasyStreak
                )
                repository.updateVocabularyWord(updatedWord)

                val toDateStr = getTodayStr()
                var newStreak = stats.streak
                if (stats.lastActiveDate.isEmpty()) {
                    newStreak = 1
                } else if (stats.lastActiveDate == getYesterdayStr()) {
                    newStreak += 1
                } else if (stats.lastActiveDate != toDateStr) {
                    newStreak = 1
                }
                val newLongestStreak = maxOf(newStreak, stats.longestStreak)

                val updatedStats = stats.copy(
                    xp = stats.xp + 5,
                    streak = newStreak,
                    longestStreak = newLongestStreak,
                    lastActiveDate = toDateStr
                )
                repository.saveUserStats(updatedStats)

                // Skip full database export & network upload (triggerFirebaseSync) on every card during active session to prevent freeze/crashes.
                // Sync will run at the end when the session is cleared/finished, keeping cloud properly in-sync.

                try {
                    val isMastered = difficulty == "easy"
                    val currentActivity = repository.getDailyActivity(toDateStr)
                    val updatedActivity = currentActivity.copy(
                        reviewsCompleted = currentActivity.reviewsCompleted + 1,
                        masteredCards = currentActivity.masteredCards + (if (isMastered) 1 else 0)
                    )
                    repository.saveDailyActivity(updatedActivity)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            } catch (e: Exception) {
                Log.e("rateRevisionWord", "Error in rateRevisionWord safety check: ${e.message}", e)
            }
        }
    }

    // Archive word (Move to DONE system)
    fun archiveWord(vocab: VocabularyEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            archiveMutex.withLock {
                val masterVocab = repository.getVocabularyById(vocab.id) ?: vocab

                val finalSeq = if (masterVocab.learnedSequence > 0L) {
                    masterVocab.learnedSequence
                } else {
                    val allVocabs = repository.getVocabularyDirect()
                    val maxSeq = allVocabs.maxOfOrNull { it.learnedSequence } ?: 0L
                    maxSeq + 1
                }

                val updated = masterVocab.copy(
                    isArchived = true,
                    isDeleted = false,
                    learnedSequence = finalSeq
                )
                repository.updateVocabularyWord(updated)
            }
            triggerFirebaseSync()
        }
    }

    // Restore word (Move back to Active Revision system)
    fun restoreWord(vocab: VocabularyEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val masterVocab = repository.getVocabularyById(vocab.id) ?: vocab
            val updated = masterVocab.copy(
                isArchived = false,
                isLearned = false,
                lastLearnedTimestamp = 0L,
                nextReviewTimestamp = 0L,
                difficultyRating = "",
                isConfused = false,
                easyStreak = 0,
                memoryStrength = 0.0,
                srsState = "learning",
                nextReview = null,
                reviewHistory = "",
                lastReviewedAt = null,
                intervalDays = 1,
                learnedSequence = 0L
            )
            repository.updateVocabularyWord(updated)
            triggerFirebaseSync()
        }
    }

    private var activeSyncJob: Job? = null

    // Trigger Firebase cloud synchronization in UI + Real Firestore Backup
    fun triggerFirebaseSync() {
        val isUserLoggedIn = firebaseService.isUserLoggedIn
        val uid = firebaseService.currentUserId
        Log.d("FIREBASE_DIAGNOSTIC", "triggerFirebaseSync(): Executed. isUserLoggedIn = $isUserLoggedIn, uid = $uid")
        
        // Prevent concurrent cloud sync operations which cause CPU / Memory spikes
        if (activeSyncJob?.isActive == true) {
            Log.d("FIREBASE_DIAGNOSTIC", "triggerFirebaseSync(): Already syncing. Skipped concurrent trigger.")
            return
        }

        activeSyncJob = launchTracked {
            _syncState.value = "SYNCING"
            try {
                if (isUserLoggedIn) {
                    val backupStr = performAllDataExport()
                    val stats = repository.getUserStats()
                    Log.d("FIREBASE_DIAGNOSTIC", "triggerFirebaseSync(): Start upload backup to Firestore for uid = $uid")
                    firebaseService.uploadBackupToFirestore(
                        backupStr,
                        stats.streak,
                        stats.xp
                    )
                    Log.d("FIREBASE_DIAGNOSTIC", "triggerFirebaseSync(): Backup upload success for uid = $uid")
                    
                    // Sync online leaderboard stats too
                    val currentActiveDays = calculateActiveLearningDaysLocal()
                    Log.d("FIREBASE_DIAGNOSTIC", "triggerFirebaseSync(): Updating leaderboard stats for uid = $uid")
                    firebaseService.updateLeaderboardStats(
                        uid = uid ?: "",
                        activeDays = currentActiveDays,
                        xp = stats.xp,
                        streak = stats.streak
                    )
                    Log.d("FIREBASE_DIAGNOSTIC", "triggerFirebaseSync(): Leaderboard update success for uid = $uid")
                } else {
                    Log.w("FIREBASE_DIAGNOSTIC", "triggerFirebaseSync(): Sync skipped because user is not logged in.")
                }
                _syncState.value = "SUCCESS"
            } catch (e: Exception) {
                Log.e("FIREBASE_DIAGNOSTIC", "triggerFirebaseSync(): Sync failure for uid = $uid. Error: ${e.message}", e)
                e.printStackTrace()
                _syncState.value = "ERROR"
            }
        }
    }

    // Manual cloud backup upload trigger
    fun forceCloudSyncUpload(onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            _syncState.value = "SYNCING"
            try {
                val backupStr = performAllDataExport()
                val stats = repository.getUserStats()
                firebaseService.uploadBackupToFirestore(backupStr, stats.streak, stats.xp)
                _syncState.value = "SUCCESS"
                onSuccess()
            } catch (e: Exception) {
                _syncState.value = "ERROR"
                onError(e.message ?: "Failed to upload to Firestore")
            }
        }
    }

    // Manual cloud backup download trigger
    fun forceCloudSyncRestore(onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            _syncState.value = "SYNCING"
            try {
                val cloudBackup = firebaseService.downloadBackupFromFirestore()
                if (cloudBackup != null) {
                    val result = performAllDataRestore(cloudBackup)
                    if (result.isSuccess) {
                        _syncState.value = "SUCCESS"
                        onSuccess()
                    } else {
                        _syncState.value = "ERROR"
                        onError(result.exceptionOrNull()?.message ?: "Database restore failed")
                    }
                } else {
                    _syncState.value = "ERROR"
                    onError("No backup snapshot found on Firestore")
                }
            } catch (e: Exception) {
                _syncState.value = "ERROR"
                onError(e.message ?: "Failed to restore from Firestore")
            }
        }
    }

    fun loginWithEmail(email: String, pssw: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                _syncState.value = "SYNCING"
                firebaseService.signInWithEmail(email, pssw)
                // Retrieve cloud backup to automatically restore
                val cloudBackupJson = firebaseService.downloadBackupFromFirestore()
                if (cloudBackupJson != null) {
                    performAllDataRestore(cloudBackupJson)
                } else {
                    // Upload current local state as initial save for user
                    val localBackup = performAllDataExport()
                    val stats = repository.getUserStats()
                    firebaseService.uploadBackupToFirestore(localBackup, stats.streak, stats.xp)
                }
                _syncState.value = "SUCCESS"
                onSuccess()
            } catch (e: Exception) {
                _syncState.value = "ERROR"
                onError(e.message ?: "Login failed")
            }
        }
    }

    fun registerAndSync(email: String, pssw: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                _syncState.value = "SYNCING"
                firebaseService.signUpWithEmail(email, pssw)
                // Newly registered: upload current local state
                val localBackup = performAllDataExport()
                val stats = repository.getUserStats()
                firebaseService.uploadBackupToFirestore(localBackup, stats.streak, stats.xp)
                _syncState.value = "SUCCESS"
                onSuccess()
            } catch (e: Exception) {
                _syncState.value = "ERROR"
                onError(e.message ?: "Registration failed")
            }
        }
    }

    fun loginAnonymouslyAndSync(onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                _syncState.value = "SYNCING"
                firebaseService.signInAnonymously()
                // Auto restore if they have a backup, else push initial state
                val cloudBackupJson = firebaseService.downloadBackupFromFirestore()
                if (cloudBackupJson != null) {
                    performAllDataRestore(cloudBackupJson)
                } else {
                    val localBackup = performAllDataExport()
                    val stats = repository.getUserStats()
                    firebaseService.uploadBackupToFirestore(localBackup, stats.streak, stats.xp)
                }
                _syncState.value = "SUCCESS"
                onSuccess()
            } catch (e: Exception) {
                _syncState.value = "ERROR"
                onError(e.message ?: "Guest Sync failed")
            }
        }
    }

    fun loginWithGoogleCredentials(idToken: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                _syncState.value = "SYNCING"
                firebaseService.signInWithGoogleToken(idToken)
                // Retrieve cloud backup to automatically restore
                val cloudBackupJson = firebaseService.downloadBackupFromFirestore()
                if (cloudBackupJson != null) {
                    performAllDataRestore(cloudBackupJson)
                } else {
                    val localBackup = performAllDataExport()
                    val stats = repository.getUserStats()
                    firebaseService.uploadBackupToFirestore(localBackup, stats.streak, stats.xp)
                }
                _syncState.value = "SUCCESS"
                onSuccess()
            } catch (e: Exception) {
                _syncState.value = "ERROR"
                onError(e.message ?: "Google Sign-In failed")
            }
        }
    }

    fun logoutFromCloud() {
        viewModelScope.launch {
            firebaseService.logout()
            _syncState.value = "SUCCESS"
        }
    }

    // Wipe database progress and stats to start afresh
    fun resetProgress() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.resetAllProgress()
            _selectedLevel.value = "ALL"
            _learningDeck.value = emptyList()
            setScreen("home")
            triggerFirebaseSync()
        }
    }

    // Add imported vocabularies to the SQLite Room database and sync with simulated Firebase Firestore
    fun importVocabularies(vocabs: List<VocabularyEntity>) {
        viewModelScope.launch(Dispatchers.IO) {
            val processed = vocabs.map {
                val withImport = it.copy(isImported = true)
                withImport.copy(validationError = validateVocabulary(withImport))
            }
            repository.insertVocabulary(processed)
            triggerFirebaseSync()

            // Update daily activity and active learning streak
            try {
                val todayStr = getTodayStr()
                val stats = repository.getUserStats()
                
                var newStreak = stats.streak
                if (stats.lastActiveDate.isEmpty()) {
                    newStreak = 1
                } else if (stats.lastActiveDate == getYesterdayStr()) {
                    newStreak += 1
                } else if (stats.lastActiveDate != todayStr) {
                    newStreak = 1
                }
                val newLongestStreak = maxOf(newStreak, stats.longestStreak)

                val updatedStats = stats.copy(
                    streak = newStreak,
                    longestStreak = newLongestStreak,
                    lastActiveDate = todayStr
                )
                repository.saveUserStats(updatedStats)

                val currentActivity = repository.getDailyActivity(todayStr)
                val updatedActivity = currentActivity.copy(
                    wordsLearned = currentActivity.wordsLearned + vocabs.size
                )
                repository.saveDailyActivity(updatedActivity)
            } catch (e: java.lang.Exception) {
                e.printStackTrace()
            }
        }
    }

    /**
     * Save Mix Import batch under an independent per-level Thema.
     * Creates a new auto-numbered Thema (01, 02, ...) for the selected CEFR level unless
     * [targetExistingThemaId] is explicitly provided to append to an existing active Thema in that level.
     */
    fun saveMixImportBatch(
        level: String,
        themaName: String,
        vocabs: List<VocabularyEntity>,
        targetExistingThemaId: String? = null,
        onCompleted: ((ThemaEntity) -> Unit)? = null
    ) {
        val cleanLevel = level.trim().uppercase().ifEmpty { "A1" }
        val cleanThemaName = themaName.trim().ifEmpty { "General Mix" }
        if (vocabs.isEmpty()) return

        viewModelScope.launch(Dispatchers.IO) {
            val targetThema = smartMixMutex.withLock {
                val resolvedThema = if (!targetExistingThemaId.isNullOrBlank()) {
                    val existing = repository.getThemaById(targetExistingThemaId)
                    if (existing != null && !existing.isDeleted && existing.cefrLevel.equals(cleanLevel, ignoreCase = true)) {
                        existing
                    } else {
                        repository.createThemaWithNextNumber(cleanLevel, cleanThemaName)
                    }
                } else {
                    repository.createThemaWithNextNumber(cleanLevel, cleanThemaName)
                }

                val levelCode = when (cleanLevel) {
                    "A1" -> 1
                    "A2" -> 2
                    "B1" -> 3
                    "B2" -> 4
                    "C1" -> 5
                    else -> 1
                }

                val processed = vocabs.map { vocab ->
                    val withThema = vocab.copy(
                        cefrLevel = cleanLevel,
                        levelCode = levelCode,
                        topic = cleanThemaName,
                        themaId = resolvedThema.themaId,
                        themaName = resolvedThema.themaName,
                        themaNumber = resolvedThema.themaNumber,
                        isImported = true
                    )
                    withThema.copy(validationError = validateVocabulary(withThema))
                }

                val insertedIds = repository.insertVocabularyReturningIds(processed)
                val nowTs = System.currentTimeMillis()
                val linkRows = processed.zip(insertedIds).map { (_, newId) ->
                    VocabThemaLinkEntity(
                        vocabId = newId.toInt(),
                        themaId = resolvedThema.themaId,
                        cefrLevel = resolvedThema.cefrLevel,
                        themaNumber = resolvedThema.themaNumber,
                        themaName = resolvedThema.themaName,
                        createdAt = nowTs
                    )
                }
                repository.insertVocabThemaLinks(linkRows)
                resolvedThema
            }
            val processedSize = vocabs.size
            triggerFirebaseSync()

            // Update daily activity and active learning streak identically to existing importer
            try {
                val todayStr = getTodayStr()
                val stats = repository.getUserStats()
                var newStreak = stats.streak
                if (stats.lastActiveDate.isEmpty()) {
                    newStreak = 1
                } else if (stats.lastActiveDate == getYesterdayStr()) {
                    newStreak += 1
                } else if (stats.lastActiveDate != todayStr) {
                    newStreak = 1
                }
                val newLongestStreak = maxOf(newStreak, stats.longestStreak)
                repository.saveUserStats(
                    stats.copy(
                        streak = newStreak,
                        longestStreak = newLongestStreak,
                        lastActiveDate = todayStr
                    )
                )
                val currentActivity = repository.getDailyActivity(todayStr)
                repository.saveDailyActivity(
                    currentActivity.copy(wordsLearned = currentActivity.wordsLearned + processedSize)
                )
            } catch (e: java.lang.Exception) {
                e.printStackTrace()
            }

            withContext(Dispatchers.Main) {
                onCompleted?.invoke(targetThema)
            }
        }
    }

    /**
     * Safely executes per-word Smart Duplicate & Thema Assignment decisions after user confirmation.
     * Supports new word creation, linking Group A unassigned words, moving or sharing Group B words
     * across multiple Themen via `vocab_thema_links`, and soft-deleting confirmed records without
     * creating duplicate VocabularyEntity rows.
     */
    fun applySmartMixBatch(
        level: String,
        themaName: String,
        items: List<SmartDuplicateItem>,
        targetExistingThemaId: String? = null,
        onCompleted: ((SmartMixApplyReport) -> Unit)? = null
    ) {
        val cleanLevel = level.trim().uppercase().ifEmpty { "A1" }
        val cleanThemaName = themaName.trim().ifEmpty { "General Mix" }

        viewModelScope.launch(Dispatchers.IO) {
            val report = smartMixMutex.withLock {
                val summary = SmartDuplicateEngine.buildSummary(
                    items = items,
                    targetThemaName = cleanThemaName,
                    targetExistingThemaId = targetExistingThemaId
                )
                if (summary.conflictError != null) {
                    return@withLock SmartMixApplyReport(
                        targetThema = null,
                        addedNewCount = 0,
                        linkedExistingCount = 0,
                        movedCount = 0,
                        keptBothCount = 0,
                        deletedCount = 0,
                        skippedCount = 0,
                        failures = listOf(summary.conflictError)
                    )
                }

                val targetThema: ThemaEntity? = if (summary.requiresTargetThema) {
                    if (!targetExistingThemaId.isNullOrBlank()) {
                        val existing = repository.getThemaById(targetExistingThemaId)
                        if (existing != null && !existing.isDeleted && existing.cefrLevel.equals(cleanLevel, ignoreCase = true)) {
                            existing
                        } else {
                            repository.createThemaWithNextNumber(cleanLevel, cleanThemaName)
                        }
                    } else {
                        repository.createThemaWithNextNumber(cleanLevel, cleanThemaName)
                    }
                } else null

                val levelCode = when (cleanLevel) {
                    "A1" -> 1
                    "A2" -> 2
                    "B1" -> 3
                    "B2" -> 4
                    "C1" -> 5
                    else -> 1
                }

                var addedNewCount = 0
                var linkedExistingCount = 0
                var movedCount = 0
                var keptBothCount = 0
                var deletedCount = 0
                var skippedCount = 0
                val failures = mutableListOf<String>()
                val nowTs = System.currentTimeMillis()

                for (item in items) {
                    try {
                        when (item.action) {
                            SmartWordAction.KEEP_UNCHANGED -> {
                                skippedCount++
                            }

                            SmartWordAction.CREATE_AS_NEW_WORD,
                            SmartWordAction.ADD_TO_NEW_THEMA -> {
                                val thema = targetThema ?: continue
                                val shouldCreateNewRow =
                                    item.bucket == SmartReviewBucket.NEW_WORD ||
                                        item.action == SmartWordAction.CREATE_AS_NEW_WORD

                                if (shouldCreateNewRow) {
                                    val withThema = item.parsedEntity.copy(
                                        id = 0,
                                        cefrLevel = cleanLevel,
                                        levelCode = levelCode,
                                        topic = thema.themaName,
                                        themaId = thema.themaId,
                                        themaName = thema.themaName,
                                        themaNumber = thema.themaNumber,
                                        isImported = true
                                    )
                                    val validated = withThema.copy(validationError = validateVocabulary(withThema))
                                    val newId = repository.insertVocabularyReturningIds(listOf(validated)).first().toInt()
                                    repository.insertVocabThemaLink(
                                        VocabThemaLinkEntity(
                                            vocabId = newId,
                                            themaId = thema.themaId,
                                            cefrLevel = thema.cefrLevel,
                                            themaNumber = thema.themaNumber,
                                            themaName = thema.themaName,
                                            createdAt = nowTs
                                        )
                                    )
                                    addedNewCount++
                                } else {
                                    val existingId = item.matchedExisting?.id ?: 0
                                    val latest = if (existingId > 0) repository.getVocabularyById(existingId) else null
                                    if (latest == null || latest.isDeleted) {
                                        failures.add("Could not link '${item.parsedEntity.word}': existing record is missing or deleted.")
                                        continue
                                    }

                                    // Preserve pre-existing Thema links if any (for POSSIBLE_MATCH records that already belong to a Thema)
                                    item.currentThemas.forEach { membership ->
                                        repository.insertVocabThemaLink(
                                            VocabThemaLinkEntity(
                                                vocabId = latest.id,
                                                themaId = membership.themaId,
                                                cefrLevel = membership.cefrLevel,
                                                themaNumber = membership.themaNumber,
                                                themaName = membership.themaName,
                                                createdAt = nowTs
                                            )
                                        )
                                    }

                                    if (latest.themaId.isBlank()) {
                                        val updatedTopic = if (latest.topic.isBlank() || latest.topic.equals("General", ignoreCase = true)) {
                                            thema.themaName
                                        } else latest.topic
                                        repository.updateVocabularyWord(
                                            latest.copy(
                                                topic = updatedTopic,
                                                themaId = thema.themaId,
                                                themaName = thema.themaName,
                                                themaNumber = thema.themaNumber
                                            )
                                        )
                                    }

                                    repository.insertVocabThemaLink(
                                        VocabThemaLinkEntity(
                                            vocabId = latest.id,
                                            themaId = thema.themaId,
                                            cefrLevel = thema.cefrLevel,
                                            themaNumber = thema.themaNumber,
                                            themaName = thema.themaName,
                                            createdAt = nowTs
                                        )
                                    )
                                    linkedExistingCount++
                                }
                            }

                            SmartWordAction.MOVE_TO_NEW_THEMA -> {
                                val thema = targetThema ?: continue
                                val existingId = item.matchedExisting?.id ?: 0
                                val latest = if (existingId > 0) repository.getVocabularyById(existingId) else null
                                if (latest == null || latest.isDeleted) {
                                    failures.add("Could not move '${item.parsedEntity.word}': existing record is missing or deleted.")
                                    continue
                                }

                                repository.deleteLinksForVocab(latest.id)
                                repository.insertVocabThemaLink(
                                    VocabThemaLinkEntity(
                                        vocabId = latest.id,
                                        themaId = thema.themaId,
                                        cefrLevel = thema.cefrLevel,
                                        themaNumber = thema.themaNumber,
                                        themaName = thema.themaName,
                                        createdAt = nowTs
                                    )
                                )
                                repository.updateVocabularyWord(
                                    latest.copy(
                                        topic = thema.themaName,
                                        themaId = thema.themaId,
                                        themaName = thema.themaName,
                                        themaNumber = thema.themaNumber
                                    )
                                )
                                movedCount++
                            }

                            SmartWordAction.KEEP_IN_BOTH_THEMEN -> {
                                val thema = targetThema ?: continue
                                val existingId = item.matchedExisting?.id ?: 0
                                val latest = if (existingId > 0) repository.getVocabularyById(existingId) else null
                                if (latest == null || latest.isDeleted) {
                                    failures.add("Could not share '${item.parsedEntity.word}': existing record is missing or deleted.")
                                    continue
                                }

                                // Ensure all current Thema memberships exist in vocab_thema_links before adding the new one
                                item.currentThemas.forEach { membership ->
                                    repository.insertVocabThemaLink(
                                        VocabThemaLinkEntity(
                                            vocabId = latest.id,
                                            themaId = membership.themaId,
                                            cefrLevel = membership.cefrLevel,
                                            themaNumber = membership.themaNumber,
                                            themaName = membership.themaName,
                                            createdAt = nowTs
                                        )
                                    )
                                }
                                repository.insertVocabThemaLink(
                                    VocabThemaLinkEntity(
                                        vocabId = latest.id,
                                        themaId = thema.themaId,
                                        cefrLevel = thema.cefrLevel,
                                        themaNumber = thema.themaNumber,
                                        themaName = thema.themaName,
                                        createdAt = nowTs
                                    )
                                )
                                if (latest.themaId.isBlank()) {
                                    repository.updateVocabularyWord(
                                        latest.copy(
                                            themaId = thema.themaId,
                                            themaName = thema.themaName,
                                            themaNumber = thema.themaNumber
                                        )
                                    )
                                }
                                keptBothCount++
                            }

                            SmartWordAction.DELETE_EXISTING -> {
                                val existingId = item.matchedExisting?.id ?: 0
                                val latest = if (existingId > 0) repository.getVocabularyById(existingId) else null
                                if (latest == null || latest.isDeleted) {
                                    failures.add("Could not delete '${item.parsedEntity.word}': existing record is missing or already deleted.")
                                    continue
                                }
                                repository.deleteLinksForVocab(latest.id)
                                repository.updateVocabularyWord(
                                    latest.copy(
                                        isDeleted = true,
                                        themaId = "",
                                        themaName = "",
                                        themaNumber = 0
                                    )
                                )
                                deletedCount++
                            }
                        }
                    } catch (e: Exception) {
                        failures.add("Failed processing '${item.parsedEntity.word}': ${e.message ?: "Unexpected error"}")
                    }
                }

                if (addedNewCount + linkedExistingCount + movedCount + keptBothCount + deletedCount > 0) {
                    triggerFirebaseSync()
                }

                if (addedNewCount > 0) {
                    try {
                        val todayStr = getTodayStr()
                        val stats = repository.getUserStats()
                        var newStreak = stats.streak
                        if (stats.lastActiveDate.isEmpty()) {
                            newStreak = 1
                        } else if (stats.lastActiveDate == getYesterdayStr()) {
                            newStreak += 1
                        } else if (stats.lastActiveDate != todayStr) {
                            newStreak = 1
                        }
                        val newLongestStreak = maxOf(newStreak, stats.longestStreak)
                        repository.saveUserStats(
                            stats.copy(
                                streak = newStreak,
                                longestStreak = newLongestStreak,
                                lastActiveDate = todayStr
                            )
                        )
                        val currentActivity = repository.getDailyActivity(todayStr)
                        repository.saveDailyActivity(
                            currentActivity.copy(wordsLearned = currentActivity.wordsLearned + addedNewCount)
                        )
                    } catch (e: java.lang.Exception) {
                        e.printStackTrace()
                    }
                }

                SmartMixApplyReport(
                    targetThema = targetThema,
                    addedNewCount = addedNewCount,
                    linkedExistingCount = linkedExistingCount,
                    movedCount = movedCount,
                    keptBothCount = keptBothCount,
                    deletedCount = deletedCount,
                    skippedCount = skippedCount,
                    failures = failures
                )
            }

            withContext(Dispatchers.Main) {
                onCompleted?.invoke(report)
            }
        }
    }

    /**
     * Creates a new per-level Thema directly from existing unassigned vocabulary records
     * belonging to [level]. Verifies live database state before writing so assigned, wrong-level,
     * or deleted records are never attached or duplicated.
     */
    fun createThemaFromExistingVocabulary(
        level: String,
        themaName: String,
        selectedVocabIds: Set<Int>,
        onCompleted: ((CreateThemaResult) -> Unit)? = null
    ) {
        val cleanLevel = level.trim().uppercase()
        val cleanThemaName = themaName.trim()

        viewModelScope.launch(Dispatchers.IO) {
            val result = smartMixMutex.withLock {
                if (cleanLevel.isEmpty()) {
                    return@withLock CreateThemaResult(
                        success = false,
                        errorMessage = "Please select a valid CEFR level."
                    )
                }

                val allDbThemas = repository.getThemasDirect()
                val nameError = ThemaCreatorEngine.validateThemaNameForCreation(
                    allThemas = allDbThemas,
                    level = cleanLevel,
                    themaName = cleanThemaName
                )
                if (nameError != null) {
                    return@withLock CreateThemaResult(
                        success = false,
                        errorMessage = nameError
                    )
                }

                if (selectedVocabIds.isEmpty()) {
                    return@withLock CreateThemaResult(
                        success = false,
                        errorMessage = "Please select at least one available word for this Thema."
                    )
                }

                val allDbLinks = repository.getVocabThemaLinksDirect()
                val verifiedRecords = mutableListOf<VocabularyEntity>()
                val invalidatedIds = mutableSetOf<Int>()
                val invalidLabels = mutableListOf<String>()

                for (vocabId in selectedVocabIds) {
                    val latest = repository.getVocabularyById(vocabId)
                    if (latest == null || latest.isDeleted) {
                        invalidatedIds.add(vocabId)
                        invalidLabels.add("#$vocabId (missing or deleted)")
                        continue
                    }
                    if (!latest.cefrLevel.equals(cleanLevel, ignoreCase = true)) {
                        invalidatedIds.add(vocabId)
                        invalidLabels.add("'${latest.word}' (Level ${latest.cefrLevel} != $cleanLevel)")
                        continue
                    }
                    val memberships = SmartDuplicateEngine.resolveActiveThemaMemberships(
                        existing = latest,
                        allThemas = allDbThemas,
                        allLinks = allDbLinks
                    )
                    if (memberships.isNotEmpty()) {
                        invalidatedIds.add(vocabId)
                        invalidLabels.add("'${latest.word}' (already assigned to ${memberships.first().displayLabel})")
                        continue
                    }
                    verifiedRecords.add(latest)
                }

                if (invalidatedIds.isNotEmpty()) {
                    return@withLock CreateThemaResult(
                        success = false,
                        errorMessage = "Selection changed before saving: ${invalidLabels.joinToString(", ")}. Invalid items were removed; please review and try again.",
                        invalidatedIds = invalidatedIds
                    )
                }

                val nowTs = System.currentTimeMillis()
                val newThema = repository.createThemaWithNextNumber(
                    level = cleanLevel,
                    themaName = cleanThemaName,
                    createdAt = nowTs
                )

                val linksToInsert = mutableListOf<VocabThemaLinkEntity>()
                for (vocab in verifiedRecords) {
                    repository.updateVocabularyWord(
                        vocab.copy(
                            themaId = newThema.themaId,
                            themaName = newThema.themaName,
                            themaNumber = newThema.themaNumber
                        )
                    )
                    linksToInsert.add(
                        VocabThemaLinkEntity(
                            vocabId = vocab.id,
                            themaId = newThema.themaId,
                            cefrLevel = newThema.cefrLevel,
                            themaNumber = newThema.themaNumber,
                            themaName = newThema.themaName,
                            createdAt = nowTs
                        )
                    )
                }
                repository.insertVocabThemaLinks(linksToInsert)
                triggerFirebaseSync()

                CreateThemaResult(
                    success = true,
                    createdThema = newThema,
                    assignedCount = verifiedRecords.size
                )
            }

            withContext(Dispatchers.Main) {
                onCompleted?.invoke(result)
            }
        }
    }

    /**
     * Safely renames an existing Thema without changing its themaId, cefrLevel, themaNumber,
     * or vocabulary relationships. Validates uniqueness within the same Level.
     */
    fun renameThemaSafely(
        thema: ThemaEntity,
        newName: String,
        onCompleted: ((RenameThemaResult) -> Unit)? = null
    ) {
        val cleanName = newName.trim()
        viewModelScope.launch(Dispatchers.IO) {
            val result = smartMixMutex.withLock {
                val liveThema = repository.getThemaById(thema.themaId)
                if (liveThema == null || liveThema.isDeleted) {
                    return@withLock RenameThemaResult(
                        success = false,
                        errorMessage = "This Thema no longer exists."
                    )
                }

                val allDbThemas = repository.getThemasDirect()
                val validationError = ThemaCreatorEngine.validateThemaNameForRename(
                    allThemas = allDbThemas,
                    themaToRename = liveThema,
                    newName = cleanName
                )
                if (validationError != null) {
                    return@withLock RenameThemaResult(
                        success = false,
                        errorMessage = validationError
                    )
                }

                if (liveThema.themaName == cleanName) {
                    return@withLock RenameThemaResult(
                        success = true,
                        updatedThema = liveThema
                    )
                }

                repository.renameThemaSafely(liveThema.themaId, cleanName)
                triggerFirebaseSync()

                RenameThemaResult(
                    success = true,
                    updatedThema = liveThema.copy(themaName = cleanName)
                )
            }

            withContext(Dispatchers.Main) {
                onCompleted?.invoke(result)
            }
        }
    }

    /**
     * Safely deletes a Thema grouping while preserving all vocabulary words and Learned Vocabulary sequence.
     */
    fun deleteThemaSafely(thema: ThemaEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            smartMixMutex.withLock {
                repository.deleteThemaSafely(thema.themaId)
            }
            triggerFirebaseSync()
        }
    }

    // Update a vocabulary word in the database and trigger sync
    fun updateVocabularyWord(vocab: VocabularyEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateVocabularyWord(vocab)
            triggerFirebaseSync()
        }
    }

    // Delete a vocabulary word from the database (soft delete) and trigger sync
    fun deleteVocabularyWord(vocab: VocabularyEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val masterVocab = repository.getVocabularyById(vocab.id) ?: vocab
            lastDeletedVocabs.value = listOf(masterVocab)
            repository.updateVocabularyWord(masterVocab.copy(isDeleted = true))
            triggerFirebaseSync()
        }
    }

    fun deleteVocabularyWordsInBatch(vocabs: List<VocabularyEntity>) {
        viewModelScope.launch(Dispatchers.IO) {
            val latestList = vocabs.map { repository.getVocabularyById(it.id) ?: it }
            lastDeletedVocabs.value = latestList
            latestList.forEach {
                repository.updateVocabularyWord(it.copy(isDeleted = true))
            }
            triggerFirebaseSync()
        }
    }

    fun undoLastVocabularyDelete() {
        val currentDeletes = lastDeletedVocabs.value
        viewModelScope.launch(Dispatchers.IO) {
            currentDeletes.forEach {
                val masterVocab = repository.getVocabularyById(it.id) ?: it
                repository.updateVocabularyWord(masterVocab.copy(isDeleted = false))
            }
            lastDeletedVocabs.value = emptyList()
            triggerFirebaseSync()
        }
    }

    fun restoreVocabularyWord(vocab: VocabularyEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val masterVocab = repository.getVocabularyById(vocab.id) ?: vocab
            repository.updateVocabularyWord(masterVocab.copy(isDeleted = false))
            triggerFirebaseSync()
        }
    }

    // Helper functions for compatible date management (API level 24+)
    private fun getTodayStr(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return sdf.format(Calendar.getInstance().time)
    }

    private fun getYesterdayStr(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DATE, -1)
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return sdf.format(cal.time)
    }

    private suspend fun updateStreakAndDailyGoal() {
        val stats = repository.getUserStats()
        val todayStr = getTodayStr()
        val yesterdayStr = getYesterdayStr()

        // Check if streak is broken
        var updatedStreak = stats.streak
        var resetTodayWords = false

        if (stats.lastActiveDate.isNotEmpty()) {
            if (stats.lastActiveDate != todayStr && stats.lastActiveDate != yesterdayStr) {
                // Streak broken!
                updatedStreak = 0
                resetTodayWords = true
            } else if (stats.lastActiveDate == yesterdayStr) {
                // New day! Reset daily counter
                resetTodayWords = true
            }
        }

        if (resetTodayWords || updatedStreak != stats.streak) {
            val refreshedStats = stats.copy(
                streak = updatedStreak,
                longestStreak = maxOf(updatedStreak, stats.longestStreak),
                wordsLearnedToday = if (resetTodayWords) 0 else stats.wordsLearnedToday
            )
            repository.saveUserStats(refreshedStats)
        }
    }

    private suspend fun migrateLearnedSequences() {
        try {
            val allVocabs = repository.allVocabulary.first()
            val unsequencedArchived = allVocabs.filter { it.isArchived && it.learnedSequence == 0L }
            if (unsequencedArchived.isNotEmpty()) {
                Log.d("ViewModel", "Migrating ${unsequencedArchived.size} unsequenced archived words...")
                val sorted = unsequencedArchived.sortedWith(
                    compareBy<VocabularyEntity> { it.lastLearnedTimestamp }
                        .thenBy { it.id }
                )
                var currentMaxSeq = allVocabs.maxOfOrNull { it.learnedSequence } ?: 0L
                val updatedList = sorted.map { vocab ->
                    currentMaxSeq += 1
                    vocab.copy(learnedSequence = currentMaxSeq)
                }
                repository.insertVocabulary(updatedList)
                Log.d("ViewModel", "Successfully migrated ${updatedList.size} archived words with chronological sequences.")
            }
        } catch (e: Exception) {
            Log.e("ViewModel", "Error migrating learned sequences: ${e.message}", e)
        }
    }

    private suspend fun checkAndPopulateDatabase() {
        val count = repository.getVocabCount()
        if (count == 0) {
            val initialVocabulary = listOf(
                // NOUNS (16 words - 40%)
                VocabularyEntity(
                    word = "der Apfel",
                    englishMeaning = "the apple",
                    banglaMeaning = "আপেল",
                    partOfSpeech = "Noun",
                    cefrLevel = "A1",
                    exampleSentence = "Ich esse einen roten Apfel.",
                    exampleTranslation = "I am eating a red apple.",
                    exampleTranslationBangla = "আমি একটি লাল আপেল খাচ্ছি।",
                    levelCode = 1,
                    article = "der",
                    pluralForm = "die Äpfel"
                ),
                VocabularyEntity(
                    word = "das Buch",
                    englishMeaning = "the book",
                    banglaMeaning = "বই",
                    partOfSpeech = "Noun",
                    cefrLevel = "A1",
                    exampleSentence = "Das Buch liegt auf dem Tisch.",
                    exampleTranslation = "The book is on the table.",
                    exampleTranslationBangla = "বইটি টেবিলের উপর আছে।",
                    levelCode = 1,
                    article = "das",
                    pluralForm = "die Bücher"
                ),
                VocabularyEntity(
                    word = "der Tisch",
                    englishMeaning = "the table",
                    banglaMeaning = "টেবিল",
                    partOfSpeech = "Noun",
                    cefrLevel = "A1",
                    exampleSentence = "Der Holztisch ist sehr alt.",
                    exampleTranslation = "The wooden table is very old.",
                    exampleTranslationBangla = "কাঠের টেবিলটি অনেক পুরোনো।",
                    levelCode = 1,
                    article = "der",
                    pluralForm = "die Tische"
                ),
                VocabularyEntity(
                    word = "die Schule",
                    englishMeaning = "the school",
                    banglaMeaning = "বিদ্যালয় (স্কুল)",
                    partOfSpeech = "Noun",
                    cefrLevel = "A1",
                    exampleSentence = "Die Kinder gehen jeden Tag zur Schule.",
                    exampleTranslation = "The children go to school every day.",
                    exampleTranslationBangla = "শিশুরা প্রতিদিন স্কুলে যায়।",
                    levelCode = 1,
                    article = "die",
                    pluralForm = "die Schulen"
                ),
                VocabularyEntity(
                    word = "die Blume",
                    englishMeaning = "the flower",
                    banglaMeaning = "ফুল",
                    partOfSpeech = "Noun",
                    cefrLevel = "A1",
                    exampleSentence = "Diese Blume riecht wunderbar.",
                    exampleTranslation = "This flower smells wonderful.",
                    exampleTranslationBangla = "এই ফুলটির সুবাস চমৎকার।",
                    levelCode = 1,
                    article = "die",
                    pluralForm = "die Blumen"
                ),
                VocabularyEntity(
                    word = "die Arbeit",
                    englishMeaning = "the work / job",
                    banglaMeaning = "কাজ / চাকরি",
                    partOfSpeech = "Noun",
                    cefrLevel = "A2",
                    exampleSentence = "Meine Arbeit macht mir großen Spaß.",
                    exampleTranslation = "I really enjoy my work.",
                    exampleTranslationBangla = "আমি আমার কাজ খুব উপভোগ করি।",
                    levelCode = 2,
                    article = "die",
                    pluralForm = "die Arbeiten"
                ),
                VocabularyEntity(
                    word = "der Bahnhof",
                    englishMeaning = "the railway station",
                    banglaMeaning = "রেলওয়ে স্টেশন",
                    partOfSpeech = "Noun",
                    cefrLevel = "A2",
                    exampleSentence = "Wir treffen uns am Bahnhof.",
                    exampleTranslation = "We will meet at the railway station.",
                    exampleTranslationBangla = "আমরা রেলওয়ে স্টেশনে দেখা করব।",
                    levelCode = 2,
                    article = "der",
                    pluralForm = "die Bahnhöfe"
                ),
                VocabularyEntity(
                    word = "das Geschenk",
                    englishMeaning = "the gift / present",
                    banglaMeaning = "উপহার",
                    partOfSpeech = "Noun",
                    cefrLevel = "A2",
                    exampleSentence = "Ich habe ein schönes Geschenk erhalten.",
                    exampleTranslation = "I received a beautiful gift.",
                    exampleTranslationBangla = "আমি একটি সুন্দর উপহার পেয়েছি।",
                    levelCode = 2,
                    article = "das",
                    pluralForm = "die Geschenke"
                ),
                VocabularyEntity(
                    word = "die Entscheidung",
                    englishMeaning = "the decision",
                    banglaMeaning = "সিদ্ধান্ত",
                    partOfSpeech = "Noun",
                    cefrLevel = "B1",
                    exampleSentence = "Das ist eine sehr wichtige Entscheidung.",
                    exampleTranslation = "That is a very important decision.",
                    exampleTranslationBangla = "এটি একটি অত্যন্ত গুরুত্বপূর্ণ সিদ্ধান্ত।",
                    levelCode = 3,
                    article = "die",
                    pluralForm = "die Entscheidungen"
                ),
                VocabularyEntity(
                    word = "die Erfahrung",
                    englishMeaning = "the experience",
                    banglaMeaning = "অভিজ্ঞতা",
                    partOfSpeech = "Noun",
                    cefrLevel = "B1",
                    exampleSentence = "Sie hat viel Erfahrung im Ausland gesammelt.",
                    exampleTranslation = "She gathered a lot of experience abroad.",
                    exampleTranslationBangla = "তিনি বিদেশে অনেক অভিজ্ঞতা অর্জন করেছেন।",
                    levelCode = 3,
                    article = "die",
                    pluralForm = "die Erfahrungen"
                ),
                VocabularyEntity(
                    word = "die Umwelt",
                    englishMeaning = "the environment",
                    banglaMeaning = "পরিবেশ",
                    partOfSpeech = "Noun",
                    cefrLevel = "B1",
                    exampleSentence = "Wir müssen das Auto stehen lassen, um die Umwelt zu schützen.",
                    exampleTranslation = "We have to leave the car to protect the environment.",
                    exampleTranslationBangla = "পরিবেশ রক্ষায় আমাদের গাড়ি চালানো বন্ধ রাখতে হবে।",
                    levelCode = 3,
                    article = "die",
                    pluralForm = "die Umwelten"
                ),
                VocabularyEntity(
                    word = "die Gelegenheit",
                    englishMeaning = "the opportunity / occasion",
                    banglaMeaning = "সুযোগ",
                    partOfSpeech = "Noun",
                    cefrLevel = "B2",
                    exampleSentence = "Diese Gelegenheit darfst du dir nicht entgehen lassen.",
                    exampleTranslation = "You must not let this opportunity pass you by.",
                    exampleTranslationBangla = "তোমার এই সুযোগটি হাতছাড়া করা উচিত হবে না।",
                    levelCode = 4,
                    article = "die",
                    pluralForm = "die Gelegenheiten"
                ),
                VocabularyEntity(
                    word = "die Herausforderung",
                    englishMeaning = "the challenge",
                    banglaMeaning = "চ্যালেঞ্জ",
                    partOfSpeech = "Noun",
                    cefrLevel = "B2",
                    exampleSentence = "Das Studium ist eine große Herausforderung.",
                    exampleTranslation = "Studying is a big challenge.",
                    exampleTranslationBangla = "পড়াশোনা করা একটি বড় চ্যালেঞ্জ।",
                    levelCode = 4,
                    article = "die",
                    pluralForm = "die Herausforderungen"
                ),
                VocabularyEntity(
                    word = "der Einfluss",
                    englishMeaning = "the influence / impact",
                    banglaMeaning = "প্রভাব",
                    partOfSpeech = "Noun",
                    cefrLevel = "B2",
                    exampleSentence = "Die Erziehung hat großen Einfluss auf Kinder.",
                    exampleTranslation = "Education has a great influence on children.",
                    exampleTranslationBangla = "শিক্ষার শিশুদের উপর দারুণ প্রভাব রয়েছে।",
                    levelCode = 4,
                    article = "der",
                    pluralForm = "die Einflüsse"
                ),
                VocabularyEntity(
                    word = "die Erwartung",
                    englishMeaning = "the expectation",
                    banglaMeaning = "প্রত্যাশা",
                    partOfSpeech = "Noun",
                    cefrLevel = "C1",
                    exampleSentence = "Er erfüllte alle unsere Erwartungen.",
                    exampleTranslation = "He met all of our expectations.",
                    exampleTranslationBangla = "তিনি আমাদের সকল প্রত্যাশা পূরণ করেছেন।",
                    levelCode = 5,
                    article = "die",
                    pluralForm = "die Erwartungen"
                ),
                VocabularyEntity(
                    word = "die Voraussetzung",
                    englishMeaning = "the prerequisite / requirement",
                    banglaMeaning = "পূর্বশর্ত / যোগ্যতা",
                    partOfSpeech = "Noun",
                    cefrLevel = "C1",
                    exampleSentence = "Ein Visum ist die Voraussetzung für die Einreise.",
                    exampleTranslation = "A visa is the requirement for entry.",
                    exampleTranslationBangla = "প্রবেশের জন্য ভিসা একটি পূর্বশর্ত।",
                    levelCode = 5,
                    article = "die",
                    pluralForm = "die Voraussetzungen"
                ),

                // VERBS (12 words - 30%)
                VocabularyEntity(
                    word = "lernen",
                    englishMeaning = "to learn / study",
                    banglaMeaning = "শেখা",
                    partOfSpeech = "Verb",
                    cefrLevel = "A1",
                    exampleSentence = "Ich lerne täglich neue deutsche Wörter.",
                    exampleTranslation = "I learn new German words daily.",
                    exampleTranslationBangla = "আমি প্রতিদিন নতুন জার্মান শব্দ শিখি।",
                    levelCode = 1,
                    perfektForm = "hat gelernt"
                ),
                VocabularyEntity(
                    word = "gehen",
                    englishMeaning = "to go / walk",
                    banglaMeaning = "যাওয়া",
                    partOfSpeech = "Verb",
                    cefrLevel = "A1",
                    exampleSentence = "Wir gehen heute Abend ins Kino.",
                    exampleTranslation = "We are going to the cinema tonight.",
                    exampleTranslationBangla = "আজ রাতে আমরা সিনেমা হলে যাচ্ছি।",
                    levelCode = 1,
                    perfektForm = "ist gegangen"
                ),
                VocabularyEntity(
                    word = "trinken",
                    englishMeaning = "to drink",
                    banglaMeaning = "পান করা",
                    partOfSpeech = "Verb",
                    cefrLevel = "A1",
                    exampleSentence = "Er trinkt am liebsten kalten Apfelsaft.",
                    exampleTranslation = "He prefers to drink cold apple juice.",
                    exampleTranslationBangla = "সে ঠান্ডা আপেলের রস পান করতে সবচেয়ে পছন্দ করে।",
                    levelCode = 1,
                    perfektForm = "hat getrunken"
                ),
                VocabularyEntity(
                    word = "verstehen",
                    englishMeaning = "to understand",
                    banglaMeaning = "বুঝতে পারা",
                    partOfSpeech = "Verb",
                    cefrLevel = "A2",
                    exampleSentence = "Ich verstehe diesen Satz überhaupt nicht.",
                    exampleTranslation = "I do not understand this sentence at all.",
                    exampleTranslationBangla = "আমি এই বাক্যটি একেবারেই বুঝতে পারছি না।",
                    levelCode = 2,
                    perfektForm = "hat verstanden"
                ),
                VocabularyEntity(
                    word = "reisen",
                    englishMeaning = "to travel",
                    banglaMeaning = "ভ্রমণ করা",
                    partOfSpeech = "Verb",
                    cefrLevel = "A2",
                    exampleSentence = "Familie Müller reist sehr gerne nach Asien.",
                    exampleTranslation = "The Müller family loves to travel to Asia.",
                    exampleTranslationBangla = "মুলার পরিবার এশিয়ায় ভ্রমণ করতে খুব পছন্দ করে।",
                    levelCode = 2,
                    perfektForm = "ist gereist"
                ),
                VocabularyEntity(
                    word = "entscheiden",
                    englishMeaning = "to decide",
                    banglaMeaning = "সিদ্ধান্ত নেওয়া",
                    partOfSpeech = "Verb",
                    cefrLevel = "B1",
                    exampleSentence = "Du musst dich jetzt schnell entscheiden.",
                    exampleTranslation = "You have to decide quickly now.",
                    exampleTranslationBangla = "তোমাকে এখন দ্রুত সিদ্ধান্ত নিতে হবে।",
                    levelCode = 3,
                    perfektForm = "hat entschieden"
                ),
                VocabularyEntity(
                    word = "empfehlen",
                    englishMeaning = "to recommend",
                    banglaMeaning = "সুপারিশ করা",
                    partOfSpeech = "Verb",
                    cefrLevel = "B1",
                    exampleSentence = "Welches Gericht können Sie mir empfehlen?",
                    exampleTranslation = "Which dish can you recommend to me?",
                    exampleTranslationBangla = "আপনি আমাকে কোন খাবারটির সুপারিশ করতে পারেন?",
                    levelCode = 3,
                    perfektForm = "hat empfohlen"
                ),
                VocabularyEntity(
                    word = "entwickeln",
                    englishMeaning = "to develop / design",
                    banglaMeaning = "উন্নয়ন করা / বিকাশ করা",
                    partOfSpeech = "Verb",
                    cefrLevel = "B2",
                    exampleSentence = "Die Ingenieure entwickeln ein umweltfreundliches Auto.",
                    exampleTranslation = "The engineers are developing an eco-friendly car.",
                    exampleTranslationBangla = "প্রকৌশলীরা একটি পরিবেশবান্ধব গাড়ি তৈরি করছেন।",
                    levelCode = 4,
                    perfektForm = "hat entwickelt"
                ),
                VocabularyEntity(
                    word = "vermeiden",
                    englishMeaning = "to avoid / prevent",
                    banglaMeaning = "এড়িয়ে চলা / বর্জন করা",
                    partOfSpeech = "Verb",
                    cefrLevel = "B2",
                    exampleSentence = "Wir sollten Missverständnisse vermeiden.",
                    exampleTranslation = "We should avoid misunderstandings.",
                    exampleTranslationBangla = "আমাদের ভুল বোঝাবুঝি এড়ানো উচিত।",
                    levelCode = 4,
                    perfektForm = "hat vermieden"
                ),
                VocabularyEntity(
                    word = "beeinflussen",
                    englishMeaning = "to influence / bias",
                    banglaMeaning = "প্রভাবিত করা",
                    partOfSpeech = "Verb",
                    cefrLevel = "B2",
                    exampleSentence = "Medien beeinflussen die öffentliche Meinung extrem.",
                    exampleTranslation = "Media extremely influences public opinion.",
                    exampleTranslationBangla = "গণমাধ্যম জনমতকে অত্যন্ত প্রভাবিত করে।",
                    levelCode = 4,
                    perfektForm = "hat beeinflusst"
                ),
                VocabularyEntity(
                    word = "unterstützen",
                    englishMeaning = "to support / aid",
                    banglaMeaning = "সমর্থন করা / সাহায্য করা",
                    partOfSpeech = "Verb",
                    cefrLevel = "C1",
                    exampleSentence = "Der Staat unterstützt kleine Unternehmen in der Krise.",
                    exampleTranslation = "The state supports small businesses in the crisis.",
                    exampleTranslationBangla = "রাষ্ট্র সংকটের সময় ক্ষুদ্র ব্যবসায়ীদের সাহায্য করে।",
                    levelCode = 5,
                    perfektForm = "hat unterstützt"
                ),
                VocabularyEntity(
                    word = "gewährleisten",
                    englishMeaning = "to guarantee / ensure",
                    banglaMeaning = "নিশ্চিত করা / জামিন হওয়া",
                    partOfSpeech = "Verb",
                    cefrLevel = "C1",
                    exampleSentence = "Wir müssen die Sicherheit aller Gäste gewährleisten.",
                    exampleTranslation = "We must guarantee the safety of all guests.",
                    exampleTranslationBangla = "আমাদের সকল অতিথির নিরাপত্তা নিশ্চিত করতে হবে।",
                    levelCode = 5,
                    perfektForm = "hat gewährleistet"
                ),

                // ADJECTIVES (8 words - 20%)
                VocabularyEntity(
                    word = "schön",
                    englishMeaning = "beautiful / nice / lovely",
                    banglaMeaning = "সুন্দর",
                    partOfSpeech = "Adjective",
                    cefrLevel = "A1",
                    exampleSentence = "Das Wetter in Berlin ist heute wirklich schön.",
                    exampleTranslation = "The weather in Berlin is really nice today.",
                    exampleTranslationBangla = "বার্লিনের আবহাওয়া আজ সত্যিই সুন্দর।",
                    levelCode = 1
                ),
                VocabularyEntity(
                    word = "klein",
                    englishMeaning = "small / little",
                    banglaMeaning = "ছোট",
                    partOfSpeech = "Adjective",
                    cefrLevel = "A1",
                    exampleSentence = "Er lebt in einer kleinen Wohnung im Zentrum.",
                    exampleTranslation = "He lives in a small apartment in the center.",
                    exampleTranslationBangla = "সে শহরের কেন্দ্রে একটি ছোট অ্যাপার্টমেন্টে বাস করে।",
                    levelCode = 1
                ),
                VocabularyEntity(
                    word = "glücklich",
                    englishMeaning = "happy / lucky",
                    banglaMeaning = "সুখী / আনন্দিত",
                    partOfSpeech = "Adjective",
                    cefrLevel = "A2",
                    exampleSentence = "Sie machen mich sehr glücklich.",
                    exampleTranslation = "You make me very happy.",
                    exampleTranslationBangla = "আপনি আমাকে অনেক সুখী করেছেন।",
                    levelCode = 2
                ),
                VocabularyEntity(
                    word = "schwierig",
                    englishMeaning = "difficult / hard",
                    banglaMeaning = "কঠিন / জটিল",
                    partOfSpeech = "Adjective",
                    cefrLevel = "A2",
                    exampleSentence = "Die deutsche Grammatik ist anfangs sehr schwierig.",
                    exampleTranslation = "German grammar is very difficult at the beginning.",
                    exampleTranslationBangla = "জার্মান ব্যাকরণ শুরুতে বেশ কঠিন।",
                    levelCode = 2
                ),
                VocabularyEntity(
                    word = "wichtig",
                    englishMeaning = "important",
                    banglaMeaning = "গুরুত্বপূর্ণ",
                    partOfSpeech = "Adjective",
                    cefrLevel = "B1",
                    exampleSentence = "Es ist wichtig, jeden Tag Wasser zu trinken.",
                    exampleTranslation = "It is important to drink water every day.",
                    exampleTranslationBangla = "প্রতিদিন জল পান করা অত্যন্ত গুরুত্বপূর্ণ।",
                    levelCode = 3
                ),
                VocabularyEntity(
                    word = "erfolgreich",
                    englishMeaning = "successful",
                    banglaMeaning = "সফল",
                    partOfSpeech = "Adjective",
                    cefrLevel = "B2",
                    exampleSentence = "Das Projekt wurde gestern erfolgreich beendet.",
                    exampleTranslation = "The project was successfully finished yesterday.",
                    exampleTranslationBangla = "প্রকল্পটি গতকাল সফলভাবে সম্পন্ন হয়েছে।",
                    levelCode = 4
                ),
                VocabularyEntity(
                    word = "zufrieden",
                    englishMeaning = "satisfied / content",
                    banglaMeaning = "সন্তুষ্ট",
                    partOfSpeech = "Adjective",
                    cefrLevel = "B2",
                    exampleSentence = "Ich bin vollkommen zufrieden mit meiner Note.",
                    exampleTranslation = "I am perfectly satisfied with my grade.",
                    exampleTranslationBangla = "আমি আমার প্রাপ্ত নম্বর নিয়ে পুরোপুরি সন্তুষ্ট।",
                    levelCode = 4
                ),
                VocabularyEntity(
                    word = "außergewöhnlich",
                    englishMeaning = "extraordinary / exceptional",
                    banglaMeaning = "অসাধারণ / ব্যতিক্রমী",
                    partOfSpeech = "Adjective",
                    cefrLevel = "C1",
                    exampleSentence = "Er hat eine außergewöhnliche Gabe für Sprachen.",
                    exampleTranslation = "He has an extraordinary talent for languages.",
                    exampleTranslationBangla = "ভাষার প্রতি তার অসাধারণ প্রতিভা রয়েছে।",
                    levelCode = 5
                ),

                // OTHERS (4 words - 10%)
                VocabularyEntity(
                    word = "immer",
                    englishMeaning = "always",
                    banglaMeaning = "সব সময়",
                    partOfSpeech = "Other",
                    cefrLevel = "A1",
                    exampleSentence = "Er hat immer ein Lächeln im Gesicht.",
                    exampleTranslation = "He always has a smile on his face.",
                    exampleTranslationBangla = "তার মুখে সবসময় হাসি লেগে থাকে।",
                    levelCode = 1
                ),
                VocabularyEntity(
                    word = "zwischen",
                    englishMeaning = "between",
                    banglaMeaning = "মধ্যে / দুইয়ের মাঝে",
                    partOfSpeech = "Other",
                    cefrLevel = "A2",
                    exampleSentence = "Der Stift liegt zwischen den Heften.",
                    exampleTranslation = "The pen lies between the notebooks.",
                    exampleTranslationBangla = "কলমটি নোটবইগুলোর মাঝে রয়েছে।",
                    levelCode = 2
                ),
                VocabularyEntity(
                    word = "obwohl",
                    englishMeaning = "although",
                    banglaMeaning = "যদিও",
                    partOfSpeech = "Other",
                    cefrLevel = "B1",
                    exampleSentence = "Wir gingen spazieren, obwohl es stark regnete.",
                    exampleTranslation = "We went for a walk although it was raining hard.",
                    exampleTranslationBangla = "ভারী বৃষ্টি সত্ত্বেও আমরা হাঁটতে গিয়েছিলাম।",
                    levelCode = 3
                ),
                VocabularyEntity(
                    word = "jedoch",
                    englishMeaning = "however / yet",
                    banglaMeaning = "যাইহোক / তবুও",
                    partOfSpeech = "Other",
                    cefrLevel = "B2",
                    exampleSentence = "Der Plan klingt genial, hat jedoch ein Risiko.",
                    exampleTranslation = "The plan sounds genius, yet contains a risk.",
                    exampleTranslationBangla = "পরিকল্পনাটি চমৎকার শোনালেও এর একটি ঝুঁকি রয়েছে।",
                    levelCode = 4
                )
            )
            val detectedVocabulary = initialVocabulary.map { vocab ->
                if (vocab.topic == "General") {
                    vocab.copy(topic = com.example.data.database.detectTopic(vocab.word, vocab.englishMeaning, vocab.banglaMeaning))
                } else {
                    vocab
                }
            }
            repository.insertVocabulary(detectedVocabulary)
        }
        
        // Check and pre-populate connectors
        repository.allConnectors.firstOrNull()?.let { currentList ->
            if (currentList.isEmpty()) {
                val defaultConnectors = listOf(
                    // A1 Connectors
                    ConnectorEntity(
                        connector = "und",
                        cefrLevel = "A1",
                        englishMeaning = "and",
                        banglaMeaning = "এবং",
                        connectorType = "Hauptsatz",
                        grammarRule = "Pos 0 connector (No change in word order)",
                        exampleSentence = "Ich trinke Wasser und ich esse Brot."
                    ),
                    ConnectorEntity(
                        connector = "aber",
                        cefrLevel = "A1",
                        englishMeaning = "but",
                        banglaMeaning = "কিন্তু",
                        connectorType = "Hauptsatz",
                        grammarRule = "Pos 0 connector (No change in word order)",
                        exampleSentence = "Ich liebe Tee, aber ich trinke Kaffee."
                    ),
                    ConnectorEntity(
                        connector = "oder",
                        cefrLevel = "A1",
                        englishMeaning = "or",
                        banglaMeaning = "অথবা",
                        connectorType = "Hauptsatz",
                        grammarRule = "Pos 0 connector (No change in word order)",
                        exampleSentence = "Spielst du Fußball oder lernst du Deutsch?"
                    ),
                    ConnectorEntity(
                        connector = "denn",
                        cefrLevel = "A1",
                        englishMeaning = "because",
                        banglaMeaning = "कारण",
                        connectorType = "Hauptsatz",
                        grammarRule = "Pos 0 connector, followed by Subject + Verb",
                        exampleSentence = "Ich trinke Wasser, denn ich habe Durst."
                    ),
                    // A2 Connectors
                    ConnectorEntity(
                        connector = "weil",
                        cefrLevel = "A2",
                        englishMeaning = "because",
                        banglaMeaning = "যেহেতু / কারণ",
                        connectorType = "Nebensatz",
                        grammarRule = "Triggers Nebensatz (conjugating verb to the very end)",
                        exampleSentence = "Ich lerne Deutsch, weil ich in Berlin wohnen will."
                    ),
                    ConnectorEntity(
                        connector = "dass",
                        cefrLevel = "A2",
                        englishMeaning = "that",
                        banglaMeaning = "যে",
                        connectorType = "Nebensatz",
                        grammarRule = "Triggers Nebensatz (conjugating verb to the very end)",
                        exampleSentence = "Ich weiß, dass du fleißig bist."
                    ),
                    ConnectorEntity(
                        connector = "wenn",
                        cefrLevel = "A2",
                        englishMeaning = "if / when",
                        banglaMeaning = "যদি / যখন",
                        connectorType = "Nebensatz",
                        grammarRule = "Triggers Nebensatz. If clause is first: Nebensatz verbs, then main verb.",
                        exampleSentence = "Wenn es regnet, bleibe ich zu Hause."
                    ),
                    // B1 Connectors
                    ConnectorEntity(
                        connector = "obwohl",
                        cefrLevel = "B1",
                        englishMeaning = "although",
                        banglaMeaning = "যদিও",
                        connectorType = "Nebensatz",
                        grammarRule = "Triggers Nebensatz (conjugating verb to the very end)",
                        exampleSentence = "Obwohl ich müde bin, lerne ich Deutsch."
                    ),
                    ConnectorEntity(
                        connector = "während",
                        cefrLevel = "B1",
                        englishMeaning = "while",
                        banglaMeaning = "যখন / চলাকালীন",
                        connectorType = "Nebensatz",
                        grammarRule = "Triggers Nebensatz (conjugating verb to the very end)",
                        exampleSentence = "Während ich koche, höre ich Musik."
                    ),
                    ConnectorEntity(
                        connector = "nachdem",
                        cefrLevel = "B1",
                        englishMeaning = "after (past actions)",
                        banglaMeaning = "পরে",
                        connectorType = "Nebensatz",
                        grammarRule = "Triggers Nebensatz. Often requires tense shift (Plusquamperfekt -> Perfekt/Präteritum)",
                        exampleSentence = "Nachdem wir gegessen hatten, gingen wir spazieren."
                    ),
                    // B2 Connectors
                    ConnectorEntity(
                        connector = "sodass",
                        cefrLevel = "B2",
                        englishMeaning = "so that",
                        banglaMeaning = "যাতে / যার ফলে",
                        connectorType = "Nebensatz",
                        grammarRule = "Triggers Nebensatz (conjugating verb to the very end)",
                        exampleSentence = "Er hat viel gelernt, sodass er die Prüfung bestand."
                    ),
                    ConnectorEntity(
                        connector = "indem",
                        cefrLevel = "B2",
                        englishMeaning = "by / by doing",
                        banglaMeaning = "এর মাধ্যমে",
                        connectorType = "Nebensatz",
                        grammarRule = "Triggers Nebensatz (conjugating verb to the very end)",
                        exampleSentence = "Man lernt eine Sprache, indem man sie spricht."
                    ),
                    ConnectorEntity(
                        connector = "falls",
                        cefrLevel = "B2",
                        englishMeaning = "in case / if",
                        banglaMeaning = "যদি",
                        connectorType = "Nebensatz",
                        grammarRule = "Triggers Nebensatz (conjugating verb to the very end)",
                        exampleSentence = "Falls du Hilfe brauchst, ruf mich an."
                    ),
                    // C1 Connectors
                    ConnectorEntity(
                        connector = "zumal",
                        cefrLevel = "C1",
                        englishMeaning = "especially since / particularly as",
                        banglaMeaning = "বিশেষ করে যেহেতু",
                        connectorType = "Nebensatz",
                        grammarRule = "Triggers Nebensatz (conjugating verb to the very end)",
                        exampleSentence = "Ich bleibe heute im Bett, zumal das Wetter furchtbar ist."
                    ),
                    ConnectorEntity(
                        connector = "insofern",
                        cefrLevel = "C1",
                        englishMeaning = "insofar as / to that extent",
                        banglaMeaning = "সেই দিক থেকে",
                        connectorType = "Adverb",
                        grammarRule = "Triggers inversion (Verb in Position 2, immediately following the adverb)",
                        exampleSentence = "Das stimmt, insofern hast du recht."
                    ),
                    ConnectorEntity(
                        connector = "alldieweil",
                        cefrLevel = "C1",
                        englishMeaning = "because / since (poetic/archaic)",
                        banglaMeaning = "যেহেতু (ঐতিহাসিক)",
                        connectorType = "Nebensatz",
                        grammarRule = "Triggers Nebensatz (conjugating verb to the very end)",
                        exampleSentence = "Er kam zu spät, alldieweil sein Zug ausfiel."
                    )
                )
                repository.insertConnectors(defaultConnectors)
            }
        }

        // Check and pre-populate prepositions
        repository.allPrepositions.firstOrNull()?.let { pList ->
            if (pList.isEmpty()) {
                val defaultPrepositions = listOf(
                    PrepositionEntity(
                        preposition = "mit",
                        cefrLevel = "A1",
                        requiredCase = "Dativ",
                        englishMeaning = "with",
                        banglaMeaning = "সাথে",
                        usageRule = "Mit requires Dativ case (e.g., mit meinem)",
                        exampleSentence = "Ich gehe mit meinem Freund."
                    ),
                    PrepositionEntity(
                        preposition = "für",
                        cefrLevel = "A1",
                        requiredCase = "Akkusativ",
                        englishMeaning = "for",
                        banglaMeaning = "জন্য",
                        usageRule = "Für requires Akkusativ case (e.g., für dich)",
                        exampleSentence = "Das Geschenk ist für dich."
                    ),
                    PrepositionEntity(
                        preposition = "ohne",
                        cefrLevel = "A1",
                        requiredCase = "Akkusativ",
                        englishMeaning = "without",
                        banglaMeaning = "ছাড়া",
                        usageRule = "Ohne requires Akkusativ case (e.g., ohne dich)",
                        exampleSentence = "Ich trinke Kaffee ohne Milch."
                    ),
                    PrepositionEntity(
                        preposition = "bei",
                        cefrLevel = "A1",
                        requiredCase = "Dativ",
                        englishMeaning = "at / with",
                        banglaMeaning = "কাছে",
                        usageRule = "Bei requires Dativ case (usually spatial/professional localizations)",
                        exampleSentence = "Ich wohne bei meinen Eltern."
                    ),
                    PrepositionEntity(
                        preposition = "an",
                        cefrLevel = "A2",
                        requiredCase = "Akkusativ + Dativ",
                        englishMeaning = "on / at (vertical surface)",
                        banglaMeaning = "দ্বারা / এ",
                        usageRule = "Wo? (Static) -> 🔵 Dat | Wohin? (Motion) -> 🔴 Akk",
                        exampleSentence = "Das Bild hängt an der Wand."
                    ),
                    PrepositionEntity(
                        preposition = "auf",
                        cefrLevel = "A2",
                        requiredCase = "Akkusativ + Dativ",
                        englishMeaning = "on top of (horizontal surface)",
                        banglaMeaning = "উপরে",
                        usageRule = "Wo? (Static) -> 🔵 Dat | Wohin? (Motion) -> 🔴 Akk",
                        exampleSentence = "Das Buch liegt auf dem Tisch."
                    ),
                    PrepositionEntity(
                        preposition = "in",
                        cefrLevel = "A2",
                        requiredCase = "Akkusativ + Dativ",
                        englishMeaning = "in / into",
                        banglaMeaning = "মধ্যে",
                        usageRule = "Wo? (Static) -> 🔵 Dat | Wohin? (Motion) -> 🔴 Akk",
                        exampleSentence = "Ich gehe in das Kino."
                    ),
                    PrepositionEntity(
                        preposition = "über",
                        cefrLevel = "A2",
                        requiredCase = "Akkusativ + Dativ",
                        englishMeaning = "over / about",
                        banglaMeaning = "ওপর / সম্পর্কে",
                        usageRule = "Wo? (Static) -> 🔵 Dat | Wohin? (Motion) -> 🔴 Akk",
                        exampleSentence = "Die Lampe hängt über dem Tisch."
                    ),
                    PrepositionEntity(
                        preposition = "trotz",
                        cefrLevel = "B1",
                        requiredCase = "Genitiv",
                        englishMeaning = "despite",
                        banglaMeaning = "সত্ত্বেও",
                        usageRule = "Trotz requires Genitiv (Dativ is acceptable in colloquial spoken German)",
                        exampleSentence = "Trotz des Regens gehe ich spazieren."
                    ),
                    PrepositionEntity(
                        preposition = "während",
                        cefrLevel = "B1",
                        requiredCase = "Genitiv",
                        englishMeaning = "during",
                        banglaMeaning = "চলাকালীন",
                        usageRule = "Während requires Genitiv (e.g., während der Fahrt)",
                        exampleSentence = "Während der Fahrt schlafe ich."
                    ),
                    PrepositionEntity(
                        preposition = "innerhalb",
                        cefrLevel = "B1",
                        requiredCase = "Genitiv",
                        englishMeaning = "within",
                        banglaMeaning = "মধ্যে / অভ্যন্তরে",
                        usageRule = "Innerhalb requires Genitiv (usually spatial or temporal limits)",
                        exampleSentence = "Innerhalb einer Woche antworte ich."
                    ),
                    PrepositionEntity(
                        preposition = "hinsichtlich",
                        cefrLevel = "B2",
                        requiredCase = "Genitiv",
                        englishMeaning = "regarding / with respect to",
                        banglaMeaning = "বিষয়ে / ক্ষেত্রে",
                        usageRule = "Hinsichtlich requires Genitiv case",
                        exampleSentence = "Hinsichtlich der Fragen helfe ich dir."
                    ),
                    PrepositionEntity(
                        preposition = "zufolge",
                        cefrLevel = "B2",
                        requiredCase = "Dativ",
                        englishMeaning = "according to",
                        banglaMeaning = "অনুযায়ী",
                        usageRule = "Post-positioned: Placed AFTER the noun, requiring Dativ case",
                        exampleSentence = "Ihrem Bericht zufolge ist alles gut."
                    ),
                    PrepositionEntity(
                        preposition = "außerhalb",
                        cefrLevel = "C1",
                        requiredCase = "Genitiv",
                        englishMeaning = "outside",
                        banglaMeaning = "বাইরে",
                        usageRule = "Außerhalb requires Genitiv (e.g., außerhalb der Stadt)",
                        exampleSentence = "Wir wohnen außerhalb der Stadt."
                    )
                )
                repository.insertPrepositions(defaultPrepositions)
            }
        }

        // Check and pre-populate sentence patterns
        repository.allSentencePatterns.firstOrNull()?.let { spList ->
            if (spList.isEmpty()) {
                val defaultPatterns = listOf(
                    SentencePatternEntity(
                        pattern = "Ich möchte ...",
                        cefrLevel = "A1",
                        englishMeaning = "I would like to...",
                        banglaMeaning = "আমি ... চাই",
                        structureRule = "Conjugated verb 'möchte' is at position 2, main action verb (infinitive) at the end.",
                        exampleSentence = "Ich möchte einen Kaffee trinken.",
                        clauseType = "Hauptsatz",
                        grammarPattern = "Modal-like verb at pos 2, Infinitive at end"
                    ),
                    SentencePatternEntity(
                        pattern = "Kann ich ...?",
                        cefrLevel = "A1",
                        englishMeaning = "Can I...?",
                        banglaMeaning = "আমি কি ... পারি?",
                        structureRule = "Ja/Nein question. Modal verb 'kann' at position 1, main action verb (infinitive) at the end.",
                        exampleSentence = "Kann ich dir helfen?",
                        clauseType = "Ja/Nein Frage",
                        grammarPattern = "Auxiliary verb at pos 1, Infinitive at end"
                    ),
                    SentencePatternEntity(
                        pattern = "Es ist wichtig, dass...",
                        cefrLevel = "A2",
                        englishMeaning = "It is important that...",
                        banglaMeaning = "এটা গুরুত্বপূর্ণ যে...",
                        structureRule = "Nebensatz structure with 'dass' comma connector. Conjugated verb lands at the end.",
                        exampleSentence = "Es ist wichtig, dass du Deutsch lernst.",
                        clauseType = "Nebensatz",
                        grammarPattern = "dass + verb at end"
                    ),
                    SentencePatternEntity(
                        pattern = "Ich glaube, dass...",
                        cefrLevel = "A2",
                        englishMeaning = "I think/believe that...",
                        banglaMeaning = "আমি বিশ্বাস করি যে...",
                        structureRule = "Expresses opinion and triggers Nebensatz. Conjugated verb moves to the absolute end.",
                        exampleSentence = "Ich glaube, dass das Wetter schön wird.",
                        clauseType = "Nebensatz",
                        grammarPattern = "dass + verb at end"
                    ),
                    SentencePatternEntity(
                        pattern = "Es kommt darauf an, dass...",
                        cefrLevel = "B1",
                        englishMeaning = "It depends on...",
                        banglaMeaning = "এটা নির্ভর করে...",
                        structureRule = "Triggers subordinating clause (Nebensatz). The conjugated verb is placed at the end.",
                        exampleSentence = "Es kommt darauf an, wie viel Zeit du hast.",
                        clauseType = "Nebensatz",
                        grammarPattern = "da-compound + subclause"
                    ),
                    SentencePatternEntity(
                        pattern = "Ich bin der Meinung, dass...",
                        cefrLevel = "B1",
                        englishMeaning = "I am of the opinion that...",
                        banglaMeaning = "আমি মনে করি যে...",
                        structureRule = "Formal presentation of opinion. Subordinating 'dass' shifts conjugated verb to the end.",
                        exampleSentence = "Ich bin der Meinung, dass wir mehr üben sollten.",
                        clauseType = "Nebensatz",
                        grammarPattern = "dass + modal verb at end"
                    ),
                    SentencePatternEntity(
                        pattern = "Einerseits ..., andererseits ...",
                        cefrLevel = "B2",
                        englishMeaning = "On the one hand..., on the other hand...",
                        banglaMeaning = "একদিকে..., অন্যদিকে...",
                        structureRule = "Two-part connector. Invokes inversion: Connector -> Verb -> Subject in both parts.",
                        exampleSentence = "Einerseits ist es teuer, andererseits ist es sehr nützlich.",
                        clauseType = "Hauptsätze",
                        grammarPattern = "Connector + verb inversion"
                    ),
                    SentencePatternEntity(
                        pattern = "Es lässt sich sagen, dass...",
                        cefrLevel = "B2",
                        englishMeaning = "It can be said that...",
                        banglaMeaning = "এটা বলা যেতে পারে যে...",
                        structureRule = "Reflexive active substitute for passive voice, leading downstream into a 'dass' subclause.",
                        exampleSentence = "Es lässt sich sagen, dass das Experiment erfolgreich war.",
                        clauseType = "Nebensatz",
                        grammarPattern = "Es lässt sich + Infinitiv, dass..."
                    ),
                    SentencePatternEntity(
                        pattern = "Unter der Voraussetzung, dass...",
                        cefrLevel = "C1",
                        englishMeaning = "Under the condition that...",
                        banglaMeaning = "এই শর্তে যে...",
                        structureRule = "Complex multi-word subordinating trigger. Forces verb placement at final position of subclause.",
                        exampleSentence = "Unter der Voraussetzung, dass das Visum erteilt wird, reise ich im Juli.",
                        clauseType = "Nebensatz",
                        grammarPattern = "Conditional subclause + Hauptsatz inversion"
                    ),
                    SentencePatternEntity(
                        pattern = "In Anbetracht der Tatsache, dass...",
                        cefrLevel = "C1",
                        englishMeaning = "Considering the fact that...",
                        banglaMeaning = "বিষয়টি বিবেচনা করে যে...",
                        structureRule = "Prepositional Genitiv introduction, accompanied by a 'dass' clause with final verb position.",
                        exampleSentence = "In Anbetracht der Tatsache, dass er krank ist, bleibt er zu Hause.",
                        clauseType = "Nebensatz",
                        grammarPattern = "Causal factitive subclause + Hauptsatz"
                    )
                )
                repository.insertSentencePatterns(defaultPatterns)
            }
        }
        
        // Ensure default configurations exist in UserStats table
        val hasStats = repository.hasUserStats()
        if (!hasStats) {
            repository.saveUserStats(UserStatsEntity())
        }
    }

    // Connectors Learning Actions
    fun insertManualConnector(
        connector: String,
        cefrLevel: String,
        englishMeaning: String,
        banglaMeaning: String,
        connectorType: String,
        grammarRule: String,
        exampleSentence: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val entity = ConnectorEntity(
                connector = connector.trim(),
                cefrLevel = cefrLevel.trim(),
                englishMeaning = englishMeaning.trim(),
                banglaMeaning = banglaMeaning.trim(),
                connectorType = connectorType.trim(),
                grammarRule = grammarRule.trim(),
                exampleSentence = exampleSentence.trim()
            )
            repository.insertConnector(entity)
        }
    }

    fun deleteConnector(connector: ConnectorEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            lastDeletedConnectors.value = listOf(connector)
            repository.updateConnector(connector.copy(isDeleted = true))
        }
    }

    fun deleteConnectorsInBatch(connectors: List<ConnectorEntity>) {
        viewModelScope.launch(Dispatchers.IO) {
            lastDeletedConnectors.value = connectors
            connectors.forEach {
                repository.updateConnector(it.copy(isDeleted = true))
            }
        }
    }

    fun undoLastConnectorDelete() {
        val currentDeletes = lastDeletedConnectors.value
        viewModelScope.launch(Dispatchers.IO) {
            currentDeletes.forEach {
                repository.updateConnector(it.copy(isDeleted = false))
            }
            lastDeletedConnectors.value = emptyList()
        }
    }

    fun restoreConnector(connector: ConnectorEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateConnector(connector.copy(isDeleted = false))
        }
    }

    fun updateConnector(connector: ConnectorEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateConnector(connector)
        }
    }

    fun importJsonConnectors(jsonString: String): Result<Int> {
        return try {
            val trimmed = jsonString.trim()
            if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) {
                throw IllegalArgumentException("Must be a JSON Array starting with [ and ending with ]")
            }
            
            val items = mutableListOf<ConnectorEntity>()
            // Match { ... }
            val regex = "\\{[^\\}]+\\}".toRegex()
            val matches = regex.findAll(trimmed)
            for (match in matches) {
                val objectStr = match.value
                val connector = extractJsonKey(objectStr, "connector") ?: continue
                val cefrLevel = extractJsonKey(objectStr, "cefrLevel") ?: "A1"
                val englishMeaning = extractJsonKey(objectStr, "englishMeaning") ?: ""
                val banglaMeaning = extractJsonKey(objectStr, "banglaMeaning") ?: ""
                val connectorType = extractJsonKey(objectStr, "connectorType") ?: "Hauptsatz"
                val grammarRule = extractJsonKey(objectStr, "grammarRule") ?: ""
                val exampleSentence = extractJsonKey(objectStr, "exampleSentence") ?: ""
                
                val item = ConnectorEntity(
                    connector = connector,
                    cefrLevel = cefrLevel,
                    englishMeaning = englishMeaning,
                    banglaMeaning = banglaMeaning,
                    connectorType = connectorType,
                    grammarRule = grammarRule,
                    exampleSentence = exampleSentence,
                    isImported = true
                )
                items.add(item.copy(validationError = validateConnector(item)))
            }
            
            if (items.isEmpty()) {
                throw IllegalArgumentException("No valid connector elements found in JSON")
            }
            
            viewModelScope.launch(Dispatchers.IO) {
                repository.insertConnectors(items)
            }
            Result.success(items.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    private fun extractJsonKey(jsonObjStr: String, key: String): String? {
        val keyPattern = "\"$key\"\\s*:\\s*\"([^\"]*)\"".toRegex()
        val match = keyPattern.find(jsonObjStr)
        return match?.groupValues?.get(1)
    }

    fun importCsvConnectors(csvString: String): Result<Int> {
        return try {
            val lines = csvString.split("\n")
            val items = mutableListOf<ConnectorEntity>()
            for (line in lines) {
                val trimmedLine = line.trim()
                if (trimmedLine.isEmpty()) continue
                if (trimmedLine.startsWith("connector", ignoreCase = true) && trimmedLine.contains("cefr", ignoreCase = true)) {
                    continue
                }
                val parts = splitCsvLine(trimmedLine)
                if (parts.size >= 7) {
                    val item = ConnectorEntity(
                        connector = parts[0],
                        cefrLevel = parts[1],
                        englishMeaning = parts[2],
                        banglaMeaning = parts[3],
                        connectorType = parts[4],
                        grammarRule = parts[5],
                        exampleSentence = parts[6],
                        isImported = true
                    )
                    items.add(item.copy(validationError = validateConnector(item)))
                }
            }
            
            if (items.isEmpty()) {
                throw IllegalArgumentException("No valid lines containing at least 7 columns found")
            }
            
            viewModelScope.launch(Dispatchers.IO) {
                repository.insertConnectors(items)
            }
            Result.success(items.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    private fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        var cur = java.lang.StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (c == '"') {
                inQuotes = !inQuotes
            } else if (c == ',' && !inQuotes) {
                result.add(cur.toString().trim())
                cur = java.lang.StringBuilder()
            } else {
                cur.append(c)
            }
            i++
        }
        result.add(cur.toString().trim())
        return result
    }

    // Prepositions Actions Supporting manual insertion
    fun insertManualPreposition(
        preposition: String,
        cefrLevel: String,
        requiredCase: String,
        englishMeaning: String,
        banglaMeaning: String,
        usageRule: String,
        exampleSentence: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val entity = PrepositionEntity(
                preposition = preposition.trim(),
                cefrLevel = cefrLevel.trim(),
                requiredCase = requiredCase.trim(),
                englishMeaning = englishMeaning.trim(),
                banglaMeaning = banglaMeaning.trim(),
                usageRule = usageRule.trim(),
                exampleSentence = exampleSentence.trim(),
                isImported = true
            )
            repository.insertPreposition(entity.copy(validationError = validatePreposition(entity)))
        }
    }

    fun deletePreposition(preposition: PrepositionEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            lastDeletedPrepositions.value = listOf(preposition)
            repository.updatePreposition(preposition.copy(isDeleted = true))
        }
    }

    fun deletePrepositionsInBatch(prepositions: List<PrepositionEntity>) {
        viewModelScope.launch(Dispatchers.IO) {
            lastDeletedPrepositions.value = prepositions
            prepositions.forEach {
                repository.updatePreposition(it.copy(isDeleted = true))
            }
        }
    }

    fun undoLastPrepositionDelete() {
        val currentDeletes = lastDeletedPrepositions.value
        viewModelScope.launch(Dispatchers.IO) {
            currentDeletes.forEach {
                repository.updatePreposition(it.copy(isDeleted = false))
            }
            lastDeletedPrepositions.value = emptyList()
        }
    }

    fun restorePreposition(preposition: PrepositionEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updatePreposition(preposition.copy(isDeleted = false))
        }
    }

    fun updatePreposition(preposition: PrepositionEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updatePreposition(preposition)
        }
    }

    fun importJsonPrepositions(jsonString: String): Result<Int> {
        return try {
            val trimmed = jsonString.trim()
            if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) {
                throw IllegalArgumentException("Must be a JSON Array starting with [ and ending with ]")
            }
            
            val items = mutableListOf<PrepositionEntity>()
            // Match { ... }
            val regex = "\\{[^\\}]+\\}".toRegex()
            val matches = regex.findAll(trimmed)
            for (match in matches) {
                val objectStr = match.value
                val preposition = extractJsonKey(objectStr, "preposition") ?: continue
                val cefrLevel = extractJsonKey(objectStr, "cefrLevel") ?: "A1"
                val requiredCase = extractJsonKey(objectStr, "requiredCase") ?: "Akkusativ"
                val englishMeaning = extractJsonKey(objectStr, "englishMeaning") ?: ""
                val banglaMeaning = extractJsonKey(objectStr, "banglaMeaning") ?: ""
                val usageRule = extractJsonKey(objectStr, "usageRule") ?: ""
                val exampleSentence = extractJsonKey(objectStr, "exampleSentence") ?: ""
                
                val item = PrepositionEntity(
                    preposition = preposition,
                    cefrLevel = cefrLevel,
                    requiredCase = requiredCase,
                    englishMeaning = englishMeaning,
                    banglaMeaning = banglaMeaning,
                    usageRule = usageRule,
                    exampleSentence = exampleSentence,
                    isImported = true
                )
                items.add(item.copy(validationError = validatePreposition(item)))
            }
            
            if (items.isEmpty()) {
                throw IllegalArgumentException("No valid elements found in JSON")
            }
            
            viewModelScope.launch(Dispatchers.IO) {
                repository.insertPrepositions(items)
            }
            Result.success(items.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun importCsvPrepositions(csvString: String): Result<Int> {
        return try {
            val lines = csvString.split("\n")
            val items = mutableListOf<PrepositionEntity>()
            for (line in lines) {
                val trimmedLine = line.trim()
                if (trimmedLine.isEmpty()) continue
                if (trimmedLine.startsWith("preposition", ignoreCase = true) || trimmedLine.contains("requiredCase", ignoreCase = true)) {
                    continue
                }
                val parts = splitCsvLine(trimmedLine)
                if (parts.size >= 7) {
                    val item = PrepositionEntity(
                        preposition = parts[0],
                        cefrLevel = parts[1],
                        requiredCase = parts[2],
                        englishMeaning = parts[3],
                        banglaMeaning = parts[4],
                        usageRule = parts[5],
                        exampleSentence = parts[6],
                        isImported = true
                    )
                    items.add(item.copy(validationError = validatePreposition(item)))
                }
            }
            
            if (items.isEmpty()) {
                throw IllegalArgumentException("No valid CSV lines found")
            }
            
            viewModelScope.launch(Dispatchers.IO) {
                repository.insertPrepositions(items)
            }
            Result.success(items.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Sentence Patterns Actions Supporting manual operations
    fun insertManualSentencePattern(
        pattern: String,
        cefrLevel: String,
        englishMeaning: String,
        banglaMeaning: String,
        structureRule: String,
        exampleSentence: String,
        clauseType: String = "",
        grammarPattern: String = ""
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val entity = SentencePatternEntity(
                pattern = pattern.trim(),
                cefrLevel = cefrLevel.trim(),
                englishMeaning = englishMeaning.trim(),
                banglaMeaning = banglaMeaning.trim(),
                structureRule = structureRule.trim(),
                exampleSentence = exampleSentence.trim(),
                clauseType = clauseType.trim(),
                grammarPattern = grammarPattern.trim(),
                isImported = true
            )
            repository.insertSentencePattern(entity.copy(validationError = validateSentencePattern(entity)))
        }
    }

    fun deleteSentencePattern(pattern: SentencePatternEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            lastDeletedSentencePatterns.value = listOf(pattern)
            repository.updateSentencePattern(pattern.copy(isDeleted = true))
        }
    }

    fun deleteSentencePatternsInBatch(patterns: List<SentencePatternEntity>) {
        viewModelScope.launch(Dispatchers.IO) {
            lastDeletedSentencePatterns.value = patterns
            patterns.forEach {
                repository.updateSentencePattern(it.copy(isDeleted = true))
            }
        }
    }

    fun undoLastSentencePatternDelete() {
        val currentDeletes = lastDeletedSentencePatterns.value
        viewModelScope.launch(Dispatchers.IO) {
            currentDeletes.forEach {
                repository.updateSentencePattern(it.copy(isDeleted = false))
            }
            lastDeletedSentencePatterns.value = emptyList()
        }
    }

    fun restoreSentencePattern(pattern: SentencePatternEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateSentencePattern(pattern.copy(isDeleted = false))
        }
    }

    fun updateSentencePattern(pattern: SentencePatternEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateSentencePattern(pattern)
        }
    }

    fun importJsonSentencePatterns(jsonString: String): Result<Int> {
        return try {
            val trimmed = jsonString.trim()
            if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) {
                throw IllegalArgumentException("Must be a JSON Array starting with [ and ending with ]")
            }
            
            val items = mutableListOf<SentencePatternEntity>()
            // Match { ... }
            val regex = "\\{[^\\}]+\\}".toRegex()
            val matches = regex.findAll(trimmed)
            for (match in matches) {
                val objectStr = match.value
                val pattern = extractJsonKey(objectStr, "pattern") ?: continue
                val cefrLevel = extractJsonKey(objectStr, "cefrLevel") ?: "A1"
                val englishMeaning = extractJsonKey(objectStr, "englishMeaning") ?: ""
                val banglaMeaning = extractJsonKey(objectStr, "banglaMeaning") ?: ""
                val structureRule = extractJsonKey(objectStr, "structureRule") ?: ""
                val exampleSentence = extractJsonKey(objectStr, "exampleSentence") ?: ""
                val clauseType = extractJsonKey(objectStr, "clauseType") ?: ""
                val grammarPattern = extractJsonKey(objectStr, "grammarPattern") ?: ""
                
                val item = SentencePatternEntity(
                    pattern = pattern,
                    cefrLevel = cefrLevel,
                    englishMeaning = englishMeaning,
                    banglaMeaning = banglaMeaning,
                    structureRule = structureRule,
                    exampleSentence = exampleSentence,
                    clauseType = clauseType,
                    grammarPattern = grammarPattern,
                    isImported = true
                )
                items.add(item.copy(validationError = validateSentencePattern(item)))
            }
            
            if (items.isEmpty()) {
                throw IllegalArgumentException("No valid elements found in JSON")
            }
            
            viewModelScope.launch(Dispatchers.IO) {
                repository.insertSentencePatterns(items)
            }
            Result.success(items.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun importCsvSentencePatterns(csvString: String): Result<Int> {
        return try {
            val lines = csvString.split("\n")
            val items = mutableListOf<SentencePatternEntity>()
            for (line in lines) {
                val trimmedLine = line.trim()
                if (trimmedLine.isEmpty()) continue
                if (trimmedLine.startsWith("pattern", ignoreCase = true) || trimmedLine.contains("structureRule", ignoreCase = true)) {
                    continue
                }
                val parts = splitCsvLine(trimmedLine)
                if (parts.size >= 6) {
                    val pattern = parts[0]
                    val cefrLevel = parts[1]
                    val englishMeaning = parts[2]
                    val banglaMeaning = parts[3]
                    val structureRule = parts[4]
                    val exampleSentence = parts[5]
                    val clauseType = if (parts.size > 6) parts[6] else ""
                    val grammarPattern = if (parts.size > 7) parts[7] else ""
                    
                    val item = SentencePatternEntity(
                        pattern = pattern,
                        cefrLevel = cefrLevel,
                        englishMeaning = englishMeaning,
                        banglaMeaning = banglaMeaning,
                        structureRule = structureRule,
                        exampleSentence = exampleSentence,
                        clauseType = clauseType,
                        grammarPattern = grammarPattern,
                        isImported = true
                    )
                    items.add(item.copy(validationError = validateSentencePattern(item)))
                }
            }
            
            if (items.isEmpty()) {
                throw IllegalArgumentException("No valid CSV lines found")
            }
            
            viewModelScope.launch(Dispatchers.IO) {
                repository.insertSentencePatterns(items)
            }
            Result.success(items.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun validateConnector(item: ConnectorEntity): String {
        val errors = mutableListOf<String>()
        if (item.connector.isBlank()) errors.add("Connector word is empty.")
        if (item.englishMeaning.isBlank() && item.banglaMeaning.isBlank()) errors.add("Translation meaning is missing.")
        val level = item.cefrLevel.trim().uppercase()
        if (level.isBlank() || level !in listOf("A1", "A2", "B1", "B2", "C1", "C2")) {
            errors.add("Invalid CEFR Level (must be A1-C1).")
        }
        return errors.joinToString(" ")
    }

    fun restoreBackupStats(streak: Int, xp: Int, dailyGoal: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val stats = repository.getUserStats()
            val updated = stats.copy(streak = streak, xp = xp, dailyGoal = dailyGoal)
            repository.saveUserStats(updated)
        }
    }

    // Practice session state management helper
    fun savePracticeSession(category: String, mode: String, state: PracticeSessionState) {
        try {
            val adapter = moshi.adapter(PracticeSessionState::class.java)
            val json = adapter.toJson(state)
            val prefs = getApplication<Application>().getSharedPreferences("deutsch_lingo_prefs", android.content.Context.MODE_PRIVATE)
            prefs.edit().putString("practice_session_${category.lowercase()}_${mode.lowercase()}", json).apply()
            triggerFirebaseSync()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun loadPracticeSession(category: String, mode: String): PracticeSessionState? {
        return try {
            val prefs = getApplication<Application>().getSharedPreferences("deutsch_lingo_prefs", android.content.Context.MODE_PRIVATE)
            val json = prefs.getString("practice_session_${category.lowercase()}_${mode.lowercase()}", null) ?: return null
            val adapter = moshi.adapter(PracticeSessionState::class.java)
            adapter.fromJson(json)
        } catch (e: Exception) {
            null
        }
    }

    fun clearPracticeSession(category: String, mode: String) {
        try {
            val prefs = getApplication<Application>().getSharedPreferences("deutsch_lingo_prefs", android.content.Context.MODE_PRIVATE)
            prefs.edit().remove("practice_session_${category.lowercase()}_${mode.lowercase()}").apply()
            triggerFirebaseSync()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun performAllDataExport(): String = withContext(Dispatchers.IO) {
        val vocab = repository.allVocabulary.first()
        val stats = repository.getUserStats()
        val conn = repository.allConnectors.first()
        val prep = repository.allPrepositions.first()
        val pattern = repository.allSentencePatterns.first()
        val act = repository.allDailyActivity.first()
        val flds = repository.getFoldersDirect()
        val nts = repository.getNotesDirect()
        val thms = repository.getThemasDirect()
        val links = repository.getVocabThemaLinksDirect()

        val prefs = getApplication<Application>().getSharedPreferences("deutsch_lingo_prefs", android.content.Context.MODE_PRIVATE)
        val nounSess = prefs.getString("practice_session_noun", null)
        val verbSess = prefs.getString("practice_session_verb", null)
        val adjSess = prefs.getString("practice_session_adjective", null)
        val otherSess = prefs.getString("practice_session_other", null)

        val payload = BackupPayload(
            version = 1,
            timestamp = System.currentTimeMillis(),
            vocabularies = vocab,
            userStats = stats,
            connectors = conn,
            prepositions = prep,
            sentencePatterns = pattern,
            dailyActivities = act,
            folders = flds,
            notes = nts,
            practiceNounSession = nounSess,
            practiceVerbSession = verbSess,
            practiceAdjectiveSession = adjSess,
            practiceOthersSession = otherSess,
            profileUsername = getExistingUsername(),
            profileMemberSince = getExistingMemberSince(),
            themas = thms,
            vocabThemaLinks = links
        )
        val adapter = moshi.adapter(BackupPayload::class.java)
        return@withContext adapter.toJson(payload)
    }

    suspend fun performAllDataRestore(jsonString: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val adapter = moshi.adapter(BackupPayload::class.java)
            val payload = adapter.fromJson(jsonString) ?: throw IllegalArgumentException("Backup payload parsed to null.")
            
            // Validate backup version
            if (payload.version < 1) {
                throw IllegalArgumentException("Unsupported backup version: ${payload.version}")
            }

            // Smart Merge rather than clear and insert
            // 1. Vocabulary smart merge
            val localVocabs = repository.getVocabularyDirect()
            val cloudVocabs = payload.vocabularies
            
            val localVocabMap = localVocabs.associateBy { 
                "${normalizeGermanWord(it.word).lowercase().trim()}|${it.partOfSpeech.lowercase().trim()}" 
            }
            
            val vocabToInsert = ArrayList<com.example.data.database.VocabularyEntity>()
            val cloudVocabSourceIds = ArrayList<Int>()
            val vocabToUpdate = ArrayList<com.example.data.database.VocabularyEntity>()
            val cloudVocabIdToLocalId = mutableMapOf<Int, Int>()
            
            for (cloud in cloudVocabs) {
                val key = "${normalizeGermanWord(cloud.word).lowercase().trim()}|${cloud.partOfSpeech.lowercase().trim()}"
                val local = localVocabMap[key]
                if (local == null) {
                    vocabToInsert.add(cloud.copy(id = 0))
                    cloudVocabSourceIds.add(cloud.id)
                } else {
                    if (cloud.id > 0) {
                        cloudVocabIdToLocalId[cloud.id] = local.id
                    }
                    val cloudTime = cloud.lastLearnedTimestamp
                    val localTime = local.lastLearnedTimestamp
                    if (cloudTime > localTime || (!local.isLearned && cloud.isLearned)) {
                        vocabToUpdate.add(cloud.copy(id = local.id))
                    }
                }
            }
            
            if (vocabToInsert.isNotEmpty()) {
                val newIds = repository.insertVocabularyReturningIds(vocabToInsert)
                cloudVocabSourceIds.zip(newIds).forEach { (oldId, newId) ->
                    if (oldId > 0) {
                        cloudVocabIdToLocalId[oldId] = newId.toInt()
                    }
                }
            }
            for (v in vocabToUpdate) {
                repository.updateVocabularyWord(v)
            }

            // 2. User Stats smart merge
            val localStats = repository.getUserStats()
            val cloudStats = payload.userStats
            val finalStats = if (cloudStats != null) {
                val mergedXP = maxOf(localStats.xp, cloudStats.xp)
                val mergedStreak = if (cloudStats.lastActiveDate >= localStats.lastActiveDate) cloudStats.streak else localStats.streak
                val mergedLongestStreak = maxOf(localStats.longestStreak, cloudStats.longestStreak)
                val mergedWordsLearnedToday = if (cloudStats.lastActiveDate == localStats.lastActiveDate) {
                    maxOf(localStats.wordsLearnedToday, cloudStats.wordsLearnedToday)
                } else if (cloudStats.lastActiveDate > localStats.lastActiveDate) {
                    cloudStats.wordsLearnedToday
                } else {
                    localStats.wordsLearnedToday
                }
                val mergedDailyGoal = maxOf(localStats.dailyGoal, cloudStats.dailyGoal)
                val mergedLastActive = if (cloudStats.lastActiveDate >= localStats.lastActiveDate) cloudStats.lastActiveDate else localStats.lastActiveDate
                
                com.example.data.database.UserStatsEntity(
                    id = 1,
                    xp = mergedXP,
                    streak = mergedStreak,
                    longestStreak = mergedLongestStreak,
                    lastActiveDate = mergedLastActive,
                    dailyGoal = mergedDailyGoal,
                    wordsLearnedToday = mergedWordsLearnedToday
                )
            } else {
                localStats
            }
            repository.saveUserStats(finalStats)

            // 3. Connectors smart merge
            val localConnectors = repository.getConnectorsDirect()
            val cloudConnectors = payload.connectors
            
            val localConnectorMap = localConnectors.associateBy { it.connector.lowercase().trim() }
            val connectorsToInsert = ArrayList<com.example.data.database.ConnectorEntity>()
            val connectorsToUpdate = ArrayList<com.example.data.database.ConnectorEntity>()
            
            for (cloud in cloudConnectors) {
                val key = cloud.connector.lowercase().trim()
                val local = localConnectorMap[key]
                if (local == null) {
                    connectorsToInsert.add(cloud.copy(id = 0))
                } else {
                    if (cloud.lastReviewed > local.lastReviewed || (!local.isLearned && cloud.isLearned)) {
                        connectorsToUpdate.add(cloud.copy(id = local.id))
                    }
                }
            }
            
            if (connectorsToInsert.isNotEmpty()) {
                repository.insertConnectors(connectorsToInsert)
            }
            for (c in connectorsToUpdate) {
                repository.updateConnector(c)
            }

            // 4. Prepositions smart merge
            val localPrepositions = repository.getPrepositionsDirect()
            val cloudPrepositions = payload.prepositions
            
            val localPrepositionMap = localPrepositions.associateBy { it.preposition.lowercase().trim() }
            val prepositionsToInsert = ArrayList<com.example.data.database.PrepositionEntity>()
            val prepositionsToUpdate = ArrayList<com.example.data.database.PrepositionEntity>()
            
            for (cloud in cloudPrepositions) {
                val key = cloud.preposition.lowercase().trim()
                val local = localPrepositionMap[key]
                if (local == null) {
                    prepositionsToInsert.add(cloud.copy(id = 0))
                } else {
                    if (cloud.lastReviewed > local.lastReviewed || (!local.isLearned && cloud.isLearned)) {
                        prepositionsToUpdate.add(cloud.copy(id = local.id))
                    }
                }
            }
            
            if (prepositionsToInsert.isNotEmpty()) {
                repository.insertPrepositions(prepositionsToInsert)
            }
            for (p in prepositionsToUpdate) {
                repository.updatePreposition(p)
            }

            // 5. Sentence Patterns smart merge
            val localPatterns = repository.getSentencePatternsDirect()
            val cloudPatterns = payload.sentencePatterns
            
            val localPatternMap = localPatterns.associateBy { it.pattern.lowercase().trim() }
            val patternsToInsert = ArrayList<com.example.data.database.SentencePatternEntity>()
            val patternsToUpdate = ArrayList<com.example.data.database.SentencePatternEntity>()
            
            for (cloud in cloudPatterns) {
                val key = cloud.pattern.lowercase().trim()
                val local = localPatternMap[key]
                if (local == null) {
                    patternsToInsert.add(cloud.copy(id = 0))
                } else {
                    if (cloud.lastReviewed > local.lastReviewed || (!local.isLearned && cloud.isLearned)) {
                        patternsToUpdate.add(cloud.copy(id = local.id))
                    }
                }
            }
            
            if (patternsToInsert.isNotEmpty()) {
                repository.insertSentencePatterns(patternsToInsert)
            }
            for (p in patternsToUpdate) {
                repository.updateSentencePattern(p)
            }

            // 6. Daily Activities smart merge
            val localActivities = repository.getDailyActivitiesDirect()
            val cloudActivities = payload.dailyActivities
            
            val localActivityMap = localActivities.associateBy { it.date }
            val activitiesToSave = ArrayList<com.example.data.database.DailyActivityEntity>()
            
            for (cloud in cloudActivities) {
                val local = localActivityMap[cloud.date]
                if (local == null) {
                    activitiesToSave.add(cloud)
                } else {
                    val merged = com.example.data.database.DailyActivityEntity(
                        date = local.date,
                        wordsLearned = maxOf(local.wordsLearned, cloud.wordsLearned),
                        reviewsCompleted = maxOf(local.reviewsCompleted, cloud.reviewsCompleted),
                        masteredCards = maxOf(local.masteredCards, cloud.masteredCards),
                        practiceSessions = maxOf(local.practiceSessions, cloud.practiceSessions)
                    )
                    activitiesToSave.add(merged)
                }
            }
            for (act in activitiesToSave) {
                repository.saveDailyActivity(act)
            }

            // 7. Folders smart merge
            val localFolders = repository.getFoldersDirect()
            val cloudFolders = payload.folders
            
            val localFolderMap = localFolders.associateBy { it.id }
            val foldersToInsert = ArrayList<com.example.data.database.FolderEntity>()
            
            for (cloud in cloudFolders) {
                val local = localFolderMap[cloud.id]
                if (local == null) {
                    foldersToInsert.add(cloud)
                } else {
                    if (cloud.updatedAt > local.updatedAt) {
                        foldersToInsert.add(cloud)
                    }
                }
            }
            if (foldersToInsert.isNotEmpty()) {
                repository.insertFolders(foldersToInsert)
            }

            // 8. Notes smart merge
            val localNotes = repository.getNotesDirect()
            val cloudNotes = payload.notes
            
            val localNoteMap = localNotes.associateBy { it.id }
            val notesToInsert = ArrayList<com.example.data.database.NoteEntity>()
            
            for (cloud in cloudNotes) {
                val local = localNoteMap[cloud.id]
                if (local == null) {
                    notesToInsert.add(cloud)
                } else {
                    if (cloud.updatedAt > local.updatedAt) {
                        notesToInsert.add(cloud)
                    }
                }
            }
            if (notesToInsert.isNotEmpty()) {
                repository.insertNotes(notesToInsert)
            }

            // 9. Themen smart merge
            val localThemas = repository.getThemasDirect().associateBy { it.themaId }
            val cloudThemas = payload.themas
            val themasToInsert = ArrayList<ThemaEntity>()
            for (cloud in cloudThemas) {
                val local = localThemas[cloud.themaId]
                if (local == null || cloud.createdAt >= local.createdAt) {
                    themasToInsert.add(cloud)
                }
            }
            if (themasToInsert.isNotEmpty()) {
                repository.insertThemas(themasToInsert)
            }

            // 10. Multi-Thema Vocab Links smart merge + legacy primary-thema backfill
            val activeThemasById = repository.getThemasDirect().filter { !it.isDeleted }.associateBy { it.themaId }
            val remappedLinks = payload.vocabThemaLinks.mapNotNull { link ->
                val resolvedId = cloudVocabIdToLocalId[link.vocabId] ?: return@mapNotNull null
                if (!activeThemasById.containsKey(link.themaId)) return@mapNotNull null
                link.copy(vocabId = resolvedId)
            }.toMutableList()

            val postRestoreVocab = repository.getVocabularyDirect()
            val linkedKeys = remappedLinks.map { it.vocabId to it.themaId }.toMutableSet()
            for (vocab in postRestoreVocab) {
                if (!vocab.isDeleted && vocab.themaId.isNotBlank() && activeThemasById.containsKey(vocab.themaId)) {
                    val key = vocab.id to vocab.themaId
                    if (linkedKeys.add(key)) {
                        val thema = activeThemasById.getValue(vocab.themaId)
                        remappedLinks.add(
                            VocabThemaLinkEntity(
                                vocabId = vocab.id,
                                themaId = thema.themaId,
                                cefrLevel = thema.cefrLevel,
                                themaNumber = thema.themaNumber,
                                themaName = thema.themaName
                            )
                        )
                    }
                }
            }
            if (remappedLinks.isNotEmpty()) {
                repository.insertVocabThemaLinks(remappedLinks)
            }

            // Ensure restored per-Level Thema numbering has no gaps or duplicates
            val restoredLevels = activeThemasById.values.map { it.cefrLevel.trim().uppercase() }.distinct()
            for (lvl in restoredLevels) {
                repository.renumberActiveThemasForLevel(lvl)
            }

            // Restore Practice Sessions If Exists
            val prefs = getApplication<Application>().getSharedPreferences("deutsch_lingo_prefs", android.content.Context.MODE_PRIVATE)
            val editor = prefs.edit()
            payload.practiceNounSession?.let { editor.putString("practice_session_noun", it) } ?: editor.remove("practice_session_noun")
            payload.practiceVerbSession?.let { editor.putString("practice_session_verb", it) } ?: editor.remove("practice_session_verb")
            payload.practiceAdjectiveSession?.let { editor.putString("practice_session_adjective", it) } ?: editor.remove("practice_session_adjective")
            payload.practiceOthersSession?.let { editor.putString("practice_session_other", it) } ?: editor.remove("practice_session_other")
            
            // PHASE 8: Restore Profile Metadata if found
            payload.profileUsername?.let {
                editor.putString("profile_username", it)
                editor.putBoolean("onboarding_completed", true)
                val uid = firebaseService.currentUserId ?: ""
                if (uid.isNotEmpty()) {
                    editor.putString("profile_${uid}_username", it)
                }
            }
            payload.profileMemberSince?.let {
                editor.putString("profile_member_since", it)
            }
            
            editor.apply()

            // Force simulated sync/refresh update
            triggerFirebaseSync()

            Result.success(Unit)
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }

    fun validatePreposition(item: PrepositionEntity): String {
        val errors = mutableListOf<String>()
        if (item.preposition.isBlank()) errors.add("Preposition word is empty.")
        if (item.englishMeaning.isBlank() && item.banglaMeaning.isBlank()) errors.add("Translation meaning is missing.")
        if (item.requiredCase.isBlank()) errors.add("Required grammatical case is empty.")
        val level = item.cefrLevel.trim().uppercase()
        if (level.isBlank() || level !in listOf("A1", "A2", "B1", "B2", "C1", "C2")) {
            errors.add("Invalid CEFR Level (must be A1-C1).")
        }
        return errors.joinToString(" ")
    }

    fun validateSentencePattern(item: SentencePatternEntity): String {
        val errors = mutableListOf<String>()
        if (item.pattern.isBlank()) errors.add("Sentence pattern is empty.")
        if (item.englishMeaning.isBlank() && item.banglaMeaning.isBlank()) errors.add("Translation meaning is missing.")
        val level = item.cefrLevel.trim().uppercase()
        if (level.isBlank() || level !in listOf("A1", "A2", "B1", "B2", "C1", "C2")) {
            errors.add("Invalid CEFR Level (must be A1-C1).")
        }
        return errors.joinToString(" ")
    }

    fun validateVocabulary(item: VocabularyEntity): String {
        val errors = mutableListOf<String>()
        if (item.word.isBlank()) errors.add("Word is empty.")
        if (item.englishMeaning.isBlank() && item.banglaMeaning.isBlank()) errors.add("Translation meaning is missing.")
        val level = item.cefrLevel.trim().uppercase()
        if (level.isBlank() || level !in listOf("A1", "A2", "B1", "B2", "C1", "C2")) {
            errors.add("Invalid CEFR Level (must be A1-C1).")
        }
        return errors.joinToString(" ")
    }

    fun executeLiveDiagnosticTest() {
        viewModelScope.launch(Dispatchers.IO) {
            val sb = java.lang.StringBuilder()
            fun log(msg: String) {
                Log.d("FIREBASE_DIAGNOSTIC_TEST", msg)
                sb.append(msg).append("\n")
                _diagnosticResult.value = _diagnosticResult.value.copy(logs = sb.toString())
            }

            _diagnosticResult.value = FirebaseDiagnosticResult(isRunning = true, logs = "Initializing Live Firebase Diagnostic Test...\n")
            log("[DIAGNOSTIC START]")
            
            var countBefore = 0
            var countAfterAdd = 0
            var exportedCount = 0
            var backupJsonSize = 0
            var backupJsonBytes = 0
            var exceedsFirestoreLimit = false
            var uidHex = ""
            var emailHex = "anonymous"

            try {
                // Ensure Firebase User is logged in
                val isUserLoggedIn = firebaseService.isUserLoggedIn
                val uid = firebaseService.currentUserId
                val email = firebaseService.currentUserEmail ?: "anonymous"
                uidHex = uid ?: ""
                emailHex = email
                log("Auth Status: isUserLoggedIn = $isUserLoggedIn, uid = $uid, email = $email")
                
                if (!isUserLoggedIn || uid == null) {
                    log("Aborting test: No active user logged in!")
                    _diagnosticResult.value = _diagnosticResult.value.copy(
                        isRunning = false,
                        uploadSuccess = false,
                        uploadError = "User is not logged in"
                    )
                    return@launch
                }

                // Real temporary document write verification as requested by USER
                log("Executing REAL debug write test at path users/$uid/debug/test...")
                val writeSuccess = firebaseService.writeTestDocument(uid)
                if (writeSuccess) {
                    log("[PROVABLE SUCCESS] Real Firestore write succeeded at users/$uid/debug/test!")
                } else {
                    log("[PROVABLE FAILURE] Real Firestore write FAILED at users/$uid/debug/test! This points to expired/incorrect Firestore Security Rules on the server.")
                    throw Exception("Real Firestore write test failed at users/$uid/debug/test due to missing or insufficient permissions.")
                }

                // 1. Get initial local vocabulary count (including deleted, but let's count active as well)
                val localListBefore = repository.allVocabulary.first()
                countBefore = localListBefore.size
                val activeCountBefore = localListBefore.filter { !it.isDeleted }.size
                log("Local vocab count before insert: Total = $countBefore, Active = $activeCountBefore")

                // 2. Add exactly 1 new vocabulary
                val uniqueId = System.currentTimeMillis()
                val testVocab = VocabularyEntity(
                    id = 0, // auto-generated
                    word = "Test_Wort_$uniqueId",
                    englishMeaning = "Test English Meaning $uniqueId",
                    banglaMeaning = "টেস্ট বাংলা অর্থ $uniqueId",
                    partOfSpeech = "Noun",
                    cefrLevel = "A1",
                    exampleSentence = "Das ist ein Testwort.",
                    exampleTranslation = "This is a test word.",
                    topic = "General",
                    isImported = true,
                    isDeleted = false
                )
                log("Inserting 1 test word: '${testVocab.word}' to Room...")
                repository.insertVocabulary(listOf(testVocab))
                
                // Get inserted word to find its auto-generated ID
                val localListAfter = repository.allVocabulary.first()
                val insertedEntity = localListAfter.firstOrNull { it.word == testVocab.word }
                countAfterAdd = localListAfter.size
                val activeCountAfterAdd = localListAfter.filter { !it.isDeleted }.size
                log("Inserted successfully! Local count after insert: Total = $countAfterAdd, Active = $activeCountAfterAdd (ID = ${insertedEntity?.id})")

                // 3. Export all data
                log("Performing performAllDataExport()...")
                val backupStr = performAllDataExport()
                backupJsonSize = backupStr.length
                backupJsonBytes = backupStr.toByteArray(Charsets.UTF_8).size
                val maxLimitBytes = 1048576 // 1 MiB Firestore document size limit
                exceedsFirestoreLimit = backupJsonBytes > maxLimitBytes
                
                log("Export completed!")
                log("-> backupJson character count: $backupJsonSize characters")
                log("-> backupJson EXACT byte size: $backupJsonBytes bytes")
                log("-> Firestore maximum allowed document limit: $maxLimitBytes bytes (1 MiB)")
                if (exceedsFirestoreLimit) {
                    log("-> WARNING: backupJson EXACT size exceeds the 1 MiB limit by ${backupJsonBytes - maxLimitBytes} bytes!")
                } else {
                    log("-> Success: Size is within the 1 MiB limit with ${maxLimitBytes - backupJsonBytes} bytes remaining.")
                }

                // Check count within export
                val adapter = moshi.adapter(BackupPayload::class.java)
                val payload = adapter.fromJson(backupStr)
                exportedCount = payload?.vocabularies?.size ?: 0
                val exportedActiveCount = payload?.vocabularies?.filter { !it.isDeleted }?.size ?: 0
                log("Moshi parsed export payload: Total vocabularies defined = $exportedCount, Active = $exportedActiveCount")

                // Update intermediate UI state with exported data
                _diagnosticResult.value = _diagnosticResult.value.copy(
                    localCountBefore = countBefore,
                    localCountAfterAdd = countAfterAdd,
                    exportedCount = exportedCount,
                    backupJsonSize = backupJsonSize,
                    backupJsonBytes = backupJsonBytes,
                    exceedsFirestoreLimit = exceedsFirestoreLimit
                )

                // 4. Trigger cloud save (uploadBackupToFirestore)
                val stats = repository.getUserStats()
                log("Uploading backup via uploadBackupToFirestore() with total streak = ${stats.streak}, XP = ${stats.xp}...")
                firebaseService.uploadBackupToFirestore(backupStr, stats.streak, stats.xp)
                log("uploadBackupToFirestore() execution completed successfully!")

                // 5. Download cloud backup immediately
                log("Downloading backup immediately via downloadBackupFromFirestore()...")
                val downloadedBackup = firebaseService.downloadBackupFromFirestore()
                if (downloadedBackup == null) {
                    log("Failure: Downloaded backup is NULL! Firestore did not return the document or document does not exist.")
                    _diagnosticResult.value = _diagnosticResult.value.copy(
                        isRunning = false,
                        uploadSuccess = false,
                        uploadError = "Downloaded backup is null",
                        localCountBefore = countBefore,
                        localCountAfterAdd = countAfterAdd,
                        exportedCount = exportedCount,
                        backupJsonSize = backupJsonSize,
                        backupJsonBytes = backupJsonBytes,
                        exceedsFirestoreLimit = exceedsFirestoreLimit
                    )
                    return@launch
                }
                log("Download successful! Downloaded backup size = ${downloadedBackup.length} characters.")

                // Decode downloaded backup
                val downloadedPayload = adapter.fromJson(downloadedBackup)
                val downloadedCount = downloadedPayload?.vocabularies?.size ?: 0
                val downloadedActiveCount = downloadedPayload?.vocabularies?.filter { !it.isDeleted }?.size ?: 0
                log("Moshi decoded downloaded backup: Total vocabularies = $downloadedCount, Active = $downloadedActiveCount")

                // Let's check remote document details directly by reading the document again from Firestore
                val rawDbSnapshot = firebaseService.getBackupDocumentMetadata()
                val remoteXp = (rawDbSnapshot?.get("xp") as? Number)?.toInt() ?: 0
                val remoteStreak = (rawDbSnapshot?.get("streak") as? Number)?.toInt() ?: 0
                val remoteTimestamp = rawDbSnapshot?.get("timestamp") as? Long ?: 0L
                log("Remote Firestore users/{uid} fields: XP = $remoteXp, Streak = $remoteStreak, timestamp = $remoteTimestamp")

                // Compare counts
                val isMatch = (exportedCount == downloadedCount) && (downloadedCount == countAfterAdd)
                val comparisonText = if (isMatch) {
                    "SUCCESS! Count matched: Local ($countAfterAdd) == Exported ($exportedCount) == Remote Firestore ($downloadedCount)"
                } else {
                    "MISMATCH! Counts: Local = $countAfterAdd, Exported = $exportedCount, DownloadedRemote = $downloadedCount"
                }
                log("Final Evaluation: $comparisonText")

                // Let's clean up of the test word to keep database pristine
                if (insertedEntity != null) {
                    log("Cleaning up: Deleting test word from Room...")
                    repository.deleteVocabularyWord(insertedEntity)
                    val cleanList = repository.allVocabulary.first()
                    log("Cleanup complete. Local count returned to: Total = ${cleanList.size}")
                }

                _diagnosticResult.value = FirebaseDiagnosticResult(
                    isRunning = false,
                    logs = sb.toString(),
                    localCountBefore = countBefore,
                    localCountAfterAdd = countAfterAdd,
                    exportedCount = exportedCount,
                    backupJsonSize = backupJsonSize,
                    backupJsonBytes = backupJsonBytes,
                    exceedsFirestoreLimit = exceedsFirestoreLimit,
                    uploadSuccess = true,
                    remoteUid = uidHex,
                    remoteEmail = emailHex,
                    remoteXp = remoteXp,
                    remoteVocabCount = downloadedCount,
                    downloadedVocabCount = downloadedCount,
                    verificationResult = comparisonText
                )

            } catch (e: Exception) {
                val fullErrMessage = e.message ?: "Unknown Exception (e.message is null)"
                log("Error executed during diagnostic: $fullErrMessage")
                log("Exception Name: ${e.javaClass.name}")
                log("Firestore Limit Analysis:")
                if (exceedsFirestoreLimit) {
                    log("[ALERT] Since backupJsonBytes is $backupJsonBytes bytes, AND it exceeds Firestore limit (1048576 bytes), this exception was almost certainly caused by the Firestore 1MB document maximum!")
                } else {
                    log("[INFO] Since backupJsonBytes ($backupJsonBytes bytes) is below Firestore limit, the exception is likely due to network, permissions, or rule violations.")
                }
                e.printStackTrace()
                _diagnosticResult.value = FirebaseDiagnosticResult(
                    isRunning = false,
                    logs = sb.toString() + "\nEXCEPTION: ${e.stackTraceToString()}",
                    localCountBefore = countBefore,
                    localCountAfterAdd = countAfterAdd,
                    exportedCount = exportedCount,
                    backupJsonSize = backupJsonSize,
                    backupJsonBytes = backupJsonBytes,
                    exceedsFirestoreLimit = exceedsFirestoreLimit,
                    uploadSuccess = false,
                    uploadError = fullErrMessage,
                    remoteUid = uidHex,
                    remoteEmail = emailHex,
                    verificationResult = "FAILED: $fullErrMessage"
                )
            }
        }
    }

    fun calculateLanguageLevel(wordsLearned: Int): String {
        return when (wordsLearned) {
            in 0..149 -> "A1 Entry"
            in 150..349 -> "A1 Learning"
            in 350..599 -> "A1 Advanced"
            600 -> "A1 Done"
            in 601..899 -> "A2 Entry"
            in 900..1299 -> "A2 Learning"
            in 1300..1699 -> "A2 Advanced"
            1700 -> "A2 Done"
            in 1701..2299 -> "B1 Entry"
            in 2300..2899 -> "B1 Learning"
            in 2900..3499 -> "B1 Advanced"
            3500 -> "B1 Done"
            in 3501..4299 -> "B2 Entry"
            in 4300..5199 -> "B2 Learning"
            in 5200..5999 -> "B2 Advanced"
            6000 -> "B2 Done"
            in 6001..7299 -> "C1 Entry"
            in 7300..8599 -> "C1 Learning"
            in 8600..9999 -> "C1 Advanced"
            else -> "C1 Done"
        }
    }
}

data class FirebaseDiagnosticResult(
    val isRunning: Boolean = false,
    val logs: String = "",
    val localCountBefore: Int = 0,
    val localCountAfterAdd: Int = 0,
    val exportedCount: Int = 0,
    val backupJsonSize: Int = 0,
    val backupJsonBytes: Int = 0,
    val exceedsFirestoreLimit: Boolean = false,
    val uploadSuccess: Boolean? = null,
    val uploadError: String? = null,
    val remoteUid: String = "",
    val remoteEmail: String = "",
    val remoteXp: Int = 0,
    val remoteVocabCount: Int = 0,
    val downloadedVocabCount: Int = 0,
    val verificationResult: String = ""
)
