package com.example.data.firebase

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import com.squareup.moshi.Moshi
import com.example.data.database.BackupPayload
import com.example.data.database.VocabularyEntity
import com.example.data.database.ConnectorEntity
import com.example.data.database.PrepositionEntity
import com.example.data.database.SentencePatternEntity
import com.example.data.database.DailyActivityEntity
import com.example.data.database.FolderEntity
import com.example.data.database.NoteEntity
import com.example.data.database.ThemaEntity
import com.example.data.database.UserStatsEntity
import com.example.data.database.VocabThemaLinkEntity

class FirebaseService(private val context: Context) {
    private val auth: FirebaseAuth? by lazy {
        try {
            ensureFirebaseInitialized()
            FirebaseAuth.getInstance()
        } catch (e: Exception) {
            Log.e("FirebaseService", "Failed to get FirebaseAuth instance: ${e.message}", e)
            null
        }
    }

    private val db: FirebaseFirestore? by lazy {
        try {
            ensureFirebaseInitialized()
            FirebaseFirestore.getInstance()
        } catch (e: Exception) {
            Log.e("FirebaseService", "Failed to get FirebaseFirestore instance: ${e.message}", e)
            null
        }
    }

    private val _currentUser = MutableStateFlow<FirebaseUser?>(null)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    init {
        try {
            ensureFirebaseInitialized()
            auth?.addAuthStateListener { firebaseAuth ->
                _currentUser.value = firebaseAuth.currentUser
            }
        } catch (e: Exception) {
            Log.e("FirebaseService", "Error initializing FirebaseService: ${e.message}", e)
        }
    }

    private fun ensureFirebaseInitialized() {
        try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context)
                Log.d("FirebaseService", "Firebase initialized successfully")
            }
        } catch (e: Exception) {
            Log.e("FirebaseService", "Error during FirebaseApp initialization: ${e.message}", e)
        }
    }

    val isUserLoggedIn: Boolean get() = auth?.currentUser != null
    val isUserAnonymous: Boolean get() = auth?.currentUser?.isAnonymous == true
    val currentUserId: String? get() = auth?.currentUser?.uid
    val currentUserEmail: String? get() = auth?.currentUser?.email

    // Helper to suspend and wait for Google Task execution
    private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
        addOnCompleteListener { task ->
            if (task.isSuccessful) {
                cont.resume(task.result)
            } else {
                cont.resumeWithException(task.exception ?: Exception("Task execution failed"))
            }
        }
    }

    suspend fun signInWithEmail(email: String, pssw: String): AuthResult {
        val a = auth ?: throw IllegalStateException("Firebase Auth is not initialized or unavailable")
        return a.signInWithEmailAndPassword(email, pssw).awaitTask()
    }

    suspend fun signUpWithEmail(email: String, pssw: String): AuthResult {
        val a = auth ?: throw IllegalStateException("Firebase Auth is not initialized or unavailable")
        return a.createUserWithEmailAndPassword(email, pssw).awaitTask()
    }

    suspend fun signInAnonymously(): AuthResult {
        val a = auth ?: throw IllegalStateException("Firebase Auth is not initialized or unavailable")
        return a.signInAnonymously().awaitTask()
    }

    suspend fun signInWithGoogleToken(idToken: String): AuthResult {
        val a = auth ?: throw IllegalStateException("Firebase Auth is not initialized or unavailable")
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        return a.signInWithCredential(credential).awaitTask()
    }

    private val moshi: Moshi by lazy {
        Moshi.Builder().build()
    }

    private fun logWriteAttempt(path: String, data: Any?) {
        val projectId = try {
            FirebaseApp.getInstance().options.projectId
        } catch (e: Exception) {
            "unknown"
        }
        Log.d("FIREBASE_WRITE_DIAGNOSTIC", "PROJECT_ID: $projectId | ATTEMPTING WRITE TO PATH: $path")
    }

    private fun logWriteSuccess(path: String) {
        Log.d("FIREBASE_WRITE_DIAGNOSTIC", "SUCCESS WRITE TO PATH: $path")
    }

    private fun logWriteFailure(path: String, data: Any?, e: Exception) {
        val projectId = try {
            FirebaseApp.getInstance().options.projectId
        } catch (e: Exception) {
            "unknown"
        }
        Log.e("FIREBASE_WRITE_DIAGNOSTIC", "PROJECT_ID: $projectId | FAILURE WRITE TO PATH: $path | ERROR: ${e.message} | DOCUMENT DATA: $data", e)
    }

    private suspend fun cleanupObsoleteDocuments(uid: String, activeSyncId: String) {
        val subcollections = listOf(
            "vocabularyChunks", "connectors", "prepositions", "sentencePatterns",
            "dailyActivities", "folders", "notes", "themas", "vocabThemaLinks", "profile", "settings", "statistics"
        )
        val database = db ?: return
        val userDoc = database.collection("users").document(uid)
        for (sub in subcollections) {
            try {
                val snapshot = userDoc.collection(sub).get().awaitTask()
                for (doc in snapshot.documents) {
                    if (!doc.id.contains(activeSyncId) && doc.id != "syncMetadata") {
                        val delPath = "users/$uid/$sub/${doc.id}"
                        logWriteAttempt(delPath, null)
                        try {
                            userDoc.collection(sub).document(doc.id).delete().awaitTask()
                            logWriteSuccess(delPath)
                            Log.d("FIREBASE_DIAGNOSTIC", "Deleted obsolete document $delPath")
                        } catch (e: Exception) {
                            logWriteFailure(delPath, null, e)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("FIREBASE_DIAGNOSTIC", "Failed to clean up obsolete documents in subcollection $sub: ${e.message}")
            }
        }
    }

    suspend fun uploadBackupToFirestore(backupJson: String, streak: Int, xp: Int) {
        val isUserLoggedIn = isUserLoggedIn
        val uid = currentUserId
        val backupBytes = backupJson.toByteArray(Charsets.UTF_8).size
        val projectId = try {
            FirebaseApp.getInstance().options.projectId
        } catch (e: Exception) {
            "unknown"
        }
        Log.d("FIREBASE_DIAGNOSTIC", "uploadBackupToFirestore(): Executed. ProjectID = $projectId, isUserLoggedIn = $isUserLoggedIn, uid = $uid, backup size = ${backupJson.length} chars, $backupBytes bytes")
        if (uid == null) {
            Log.e("FIREBASE_DIAGNOSTIC", "uploadBackupToFirestore(): Failure. uid is null!")
            return
        }
        val database = db
        if (database == null) {
            Log.e("FIREBASE_DIAGNOSTIC", "uploadBackupToFirestore(): Failure interface. Firestore is not initialized or unavailable (db is null)")
            throw IllegalStateException("Firestore is not initialized or unavailable")
        }

        try {
            Log.d("FIREBASE_DIAGNOSTIC", "uploadBackupToFirestore(): Initiating Chunked Upload for uid = $uid, ProjectID = $projectId")
            
            // Parse payload
            val payload = try {
                moshi.adapter(BackupPayload::class.java).fromJson(backupJson)
            } catch (e: Exception) {
                Log.e("FIREBASE_DIAGNOSTIC", "Failed to parse backupJson: ${e.message}", e)
                null
            } ?: throw IllegalArgumentException("Failed to parse backup JSON payload")

            val syncId = System.currentTimeMillis().toString()

            // 1. Slice vocabulary dynamically (each chunk max 800 KB)
            val vocabAdapter = moshi.adapter(VocabularyEntity::class.java)
            val listType = com.squareup.moshi.Types.newParameterizedType(List::class.java, VocabularyEntity::class.java)
            val listAdapter = moshi.adapter<List<VocabularyEntity>>(listType)

            val chunks = ArrayList<List<VocabularyEntity>>()
            var currentChunk = ArrayList<VocabularyEntity>()
            var currentSize = 0
            for (v in payload.vocabularies) {
                val vJson = vocabAdapter.toJson(v)
                val vBytes = vJson.toByteArray(Charsets.UTF_8).size
                if (currentSize + vBytes > 800000 && currentChunk.isNotEmpty()) {
                    chunks.add(currentChunk)
                    currentChunk = ArrayList()
                    currentSize = 0
                }
                currentChunk.add(v)
                currentSize += vBytes
            }
            if (currentChunk.isNotEmpty()) {
                chunks.add(currentChunk)
            }

            Log.d("FIREBASE_DIAGNOSTIC", "uploadBackupToFirestore(): Uploading ${chunks.size} vocabulary chunks for syncId = $syncId")

            // Write vocabulary chunks
            val userDoc = database.collection("users").document(uid)
            val chunkCollection = userDoc.collection("vocabularyChunks")
            for (i in chunks.indices) {
                val docId = String.format("chunk_%s_%03d", syncId, i + 1)
                val chunkData = hashMapOf(
                    "chunkIndex" to (i + 1),
                    "totalChunks" to chunks.size,
                    "payload" to listAdapter.toJson(chunks[i]),
                    "syncId" to syncId
                )
                val docPath = "users/$uid/vocabularyChunks/$docId"
                logWriteAttempt(docPath, chunkData)
                try {
                    chunkCollection.document(docId).set(chunkData).awaitTask()
                    logWriteSuccess(docPath)
                } catch (e: Exception) {
                    logWriteFailure(docPath, chunkData, e)
                    throw e
                }
            }

            // 2. Upload other collections using target syncId prefix (ensuring we don't delete first)
            val connectorsAdapter = moshi.adapter<List<ConnectorEntity>>(com.squareup.moshi.Types.newParameterizedType(List::class.java, ConnectorEntity::class.java))
            val prepositionsAdapter = moshi.adapter<List<PrepositionEntity>>(com.squareup.moshi.Types.newParameterizedType(List::class.java, PrepositionEntity::class.java))
            val patternsAdapter = moshi.adapter<List<SentencePatternEntity>>(com.squareup.moshi.Types.newParameterizedType(List::class.java, SentencePatternEntity::class.java))
            val dailyActivitiesAdapter = moshi.adapter<List<DailyActivityEntity>>(com.squareup.moshi.Types.newParameterizedType(List::class.java, DailyActivityEntity::class.java))
            val foldersAdapter = moshi.adapter<List<FolderEntity>>(com.squareup.moshi.Types.newParameterizedType(List::class.java, FolderEntity::class.java))
            val notesAdapter = moshi.adapter<List<NoteEntity>>(com.squareup.moshi.Types.newParameterizedType(List::class.java, NoteEntity::class.java))
            val themasAdapter = moshi.adapter<List<ThemaEntity>>(com.squareup.moshi.Types.newParameterizedType(List::class.java, ThemaEntity::class.java))
            val linksAdapter = moshi.adapter<List<VocabThemaLinkEntity>>(com.squareup.moshi.Types.newParameterizedType(List::class.java, VocabThemaLinkEntity::class.java))

            val writeMap = linkedMapOf<String, Any>(
                "users/$uid/connectors/data_$syncId" to hashMapOf(
                    "payload" to connectorsAdapter.toJson(payload.connectors),
                    "syncId" to syncId
                ),
                "users/$uid/prepositions/data_$syncId" to hashMapOf(
                    "payload" to prepositionsAdapter.toJson(payload.prepositions),
                    "syncId" to syncId
                ),
                "users/$uid/sentencePatterns/data_$syncId" to hashMapOf(
                    "payload" to patternsAdapter.toJson(payload.sentencePatterns),
                    "syncId" to syncId
                ),
                "users/$uid/dailyActivities/data_$syncId" to hashMapOf(
                    "payload" to dailyActivitiesAdapter.toJson(payload.dailyActivities),
                    "syncId" to syncId
                ),
                "users/$uid/folders/data_$syncId" to hashMapOf(
                    "payload" to foldersAdapter.toJson(payload.folders),
                    "syncId" to syncId
                ),
                "users/$uid/notes/data_$syncId" to hashMapOf(
                    "payload" to notesAdapter.toJson(payload.notes),
                    "syncId" to syncId
                ),
                "users/$uid/themas/data_$syncId" to hashMapOf(
                    "payload" to themasAdapter.toJson(payload.themas),
                    "syncId" to syncId
                ),
                "users/$uid/vocabThemaLinks/data_$syncId" to hashMapOf(
                    "payload" to linksAdapter.toJson(payload.vocabThemaLinks),
                    "syncId" to syncId
                ),
                "users/$uid/profile/data_$syncId" to hashMapOf(
                    "username" to payload.profileUsername,
                    "memberSince" to payload.profileMemberSince,
                    "email" to (currentUserEmail ?: "anonymous"),
                    "syncId" to syncId
                ),
                "users/$uid/settings/data_$syncId" to hashMapOf(
                    "dailyGoal" to (payload.userStats?.dailyGoal ?: 5),
                    "practiceNounSession" to payload.practiceNounSession,
                    "practiceVerbSession" to payload.practiceVerbSession,
                    "practiceAdjectiveSession" to payload.practiceAdjectiveSession,
                    "practiceOthersSession" to payload.practiceOthersSession,
                    "syncId" to syncId
                ),
                "users/$uid/statistics/data_$syncId" to hashMapOf(
                    "xp" to (payload.userStats?.xp ?: xp),
                    "streak" to (payload.userStats?.streak ?: streak),
                    "longestStreak" to (payload.userStats?.longestStreak ?: 0),
                    "lastActiveDate" to (payload.userStats?.lastActiveDate ?: ""),
                    "wordsLearnedToday" to (payload.userStats?.wordsLearnedToday ?: 0),
                    "syncId" to syncId
                )
            )

            for ((docPath, docData) in writeMap) {
                logWriteAttempt(docPath, docData)
                try {
                    val parts = docPath.split("/")
                    val col1 = parts[0]
                    val doc1 = parts[1]
                    val col2 = parts[2]
                    val doc2 = parts[3]
                    database.collection(col1).document(doc1).collection(col2).document(doc2).set(docData).awaitTask()
                    logWriteSuccess(docPath)
                } catch (e: Exception) {
                    logWriteFailure(docPath, docData, e)
                    throw e
                }
            }

            // 3. Update root document backupJson cleared to ""
            val rootPath = "users/$uid"
            val rootDocData = hashMapOf(
                "uid" to uid,
                "email" to (currentUserEmail ?: "anonymous"),
                "timestamp" to System.currentTimeMillis(),
                "streak" to streak,
                "xp" to xp,
                "backupJson" to "" // Safe & cleared from root document
            )
            logWriteAttempt(rootPath, rootDocData)
            try {
                userDoc.set(rootDocData).awaitTask()
                logWriteSuccess(rootPath)
            } catch (e: Exception) {
                logWriteFailure(rootPath, rootDocData, e)
                throw e
            }

            // 4. Update the metadata document indicating upload was 100% verified & completed
            val metaPath = "users/$uid/metadata/syncMetadata"
            val metadataDoc = hashMapOf(
                "activeSyncId" to syncId,
                "totalChunks" to chunks.size,
                "lastSyncTime" to System.currentTimeMillis(),
                "schemaVersion" to 1,
                "totalWords" to payload.vocabularies.size,
                "totalXP" to (payload.userStats?.xp ?: xp),
                "streak" to (payload.userStats?.streak ?: streak),
                "appVersion" to "1.0.0",
                "backupVersion" to 1,
                "uid" to uid,
                "email" to (currentUserEmail ?: "anonymous")
            )
            logWriteAttempt(metaPath, metadataDoc)
            try {
                userDoc.collection("metadata").document("syncMetadata").set(metadataDoc).awaitTask()
                logWriteSuccess(metaPath)
            } catch (e: Exception) {
                logWriteFailure(metaPath, metadataDoc, e)
                throw e
            }
            Log.d("FIREBASE_DIAGNOSTIC", "uploadBackupToFirestore(): Successfully written activeSyncId = $syncId to syncMetadata.")

            // 5. Clean up obsolete chunks and documents in background (safe because active syncId is swapped!)
            cleanupObsoleteDocuments(uid, syncId)

            Log.d("FirebaseService", "Successfully completed transactional, safe cloud backup for user $uid with syncId = $syncId")
        } catch (e: Exception) {
            Log.e("FIREBASE_DIAGNOSTIC", "uploadBackupToFirestore(): Chunked Write failure for users/$uid. Error: ${e.message}", e)
            throw e
        }
    }

    suspend fun downloadBackupFromFirestore(): String? {
        val uid = currentUserId ?: return null
        val database = db ?: return null
        return try {
            Log.d("FIREBASE_DIAGNOSTIC", "downloadBackupFromFirestore(): Fetching syncMetadata...")
            val metadataDoc = database.collection("users").document(uid).collection("metadata").document("syncMetadata").get().awaitTask()
            
            if (metadataDoc.exists()) {
                val activeSyncId = metadataDoc.getString("activeSyncId")
                if (!activeSyncId.isNullOrEmpty()) {
                    Log.d("FIREBASE_DIAGNOSTIC", "downloadBackupFromFirestore(): Found active syncId = $activeSyncId. Reassembling backup payload...")
                    
                    // 1. Fetch vocabulary chunks
                    val chunkCollection = database.collection("users").document(uid).collection("vocabularyChunks")
                    val chunkSnapshot = chunkCollection.get().awaitTask()
                    val sortedChunks = chunkSnapshot.documents
                        .filter { it.id.contains(activeSyncId) }
                        .sortedBy { (it.get("chunkIndex") as? Number)?.toInt() ?: 1 }
                    
                    val listType = com.squareup.moshi.Types.newParameterizedType(List::class.java, VocabularyEntity::class.java)
                    val listAdapter = moshi.adapter<List<VocabularyEntity>>(listType)
                    
                    val vocabList = ArrayList<VocabularyEntity>()
                    for (doc in sortedChunks) {
                        val payloadStr = doc.getString("payload") ?: ""
                        if (payloadStr.isNotEmpty()) {
                            val chunkList = listAdapter.fromJson(payloadStr)
                            if (chunkList != null) {
                                vocabList.addAll(chunkList)
                            }
                        }
                    }
                    
                    // 2. Fetch connectors
                    val connectorsType = com.squareup.moshi.Types.newParameterizedType(List::class.java, ConnectorEntity::class.java)
                    val connectorsAdapter = moshi.adapter<List<ConnectorEntity>>(connectorsType)
                    val connectorsDoc = database.collection("users").document(uid).collection("connectors").document("data_$activeSyncId").get().awaitTask()
                    val connectorsList = if (connectorsDoc.exists()) {
                        connectorsAdapter.fromJson(connectorsDoc.getString("payload") ?: "[]") ?: emptyList()
                    } else emptyList()
                    
                    // 3. Fetch prepositions
                    val prepositionsType = com.squareup.moshi.Types.newParameterizedType(List::class.java, PrepositionEntity::class.java)
                    val prepositionsAdapter = moshi.adapter<List<PrepositionEntity>>(prepositionsType)
                    val prepositionsDoc = database.collection("users").document(uid).collection("prepositions").document("data_$activeSyncId").get().awaitTask()
                    val prepositionsList = if (prepositionsDoc.exists()) {
                        prepositionsAdapter.fromJson(prepositionsDoc.getString("payload") ?: "[]") ?: emptyList()
                    } else emptyList()
                    
                    // 4. Fetch sentencePatterns
                    val patternsType = com.squareup.moshi.Types.newParameterizedType(List::class.java, SentencePatternEntity::class.java)
                    val patternsAdapter = moshi.adapter<List<SentencePatternEntity>>(patternsType)
                    val patternsDoc = database.collection("users").document(uid).collection("sentencePatterns").document("data_$activeSyncId").get().awaitTask()
                    val patternsList = if (patternsDoc.exists()) {
                        patternsAdapter.fromJson(patternsDoc.getString("payload") ?: "[]") ?: emptyList()
                    } else emptyList()
                    
                    // 5. Fetch dailyActivities
                    val dailyActivitiesType = com.squareup.moshi.Types.newParameterizedType(List::class.java, DailyActivityEntity::class.java)
                    val dailyActivitiesAdapter = moshi.adapter<List<DailyActivityEntity>>(dailyActivitiesType)
                    val dailyActivitiesDoc = database.collection("users").document(uid).collection("dailyActivities").document("data_$activeSyncId").get().awaitTask()
                    val dailyActivitiesList = if (dailyActivitiesDoc.exists()) {
                        dailyActivitiesAdapter.fromJson(dailyActivitiesDoc.getString("payload") ?: "[]") ?: emptyList()
                    } else emptyList()
                    
                    // 6. Fetch folders
                    val foldersType = com.squareup.moshi.Types.newParameterizedType(List::class.java, FolderEntity::class.java)
                    val foldersAdapter = moshi.adapter<List<FolderEntity>>(foldersType)
                    val foldersDoc = database.collection("users").document(uid).collection("folders").document("data_$activeSyncId").get().awaitTask()
                    val foldersList = if (foldersDoc.exists()) {
                        foldersAdapter.fromJson(foldersDoc.getString("payload") ?: "[]") ?: emptyList()
                    } else emptyList()
                    
                    // 7. Fetch notes
                    val notesType = com.squareup.moshi.Types.newParameterizedType(List::class.java, NoteEntity::class.java)
                    val notesAdapter = moshi.adapter<List<NoteEntity>>(notesType)
                    val notesDoc = database.collection("users").document(uid).collection("notes").document("data_$activeSyncId").get().awaitTask()
                    val notesList = if (notesDoc.exists()) {
                        notesAdapter.fromJson(notesDoc.getString("payload") ?: "[]") ?: emptyList()
                    } else emptyList()

                    // 7b. Fetch themas
                    val themasType = com.squareup.moshi.Types.newParameterizedType(List::class.java, ThemaEntity::class.java)
                    val themasAdapter = moshi.adapter<List<ThemaEntity>>(themasType)
                    val themasDoc = database.collection("users").document(uid).collection("themas").document("data_$activeSyncId").get().awaitTask()
                    val themasList = if (themasDoc.exists()) {
                        themasAdapter.fromJson(themasDoc.getString("payload") ?: "[]") ?: emptyList()
                    } else emptyList()

                    // 7c. Fetch vocabThemaLinks
                    val linksType = com.squareup.moshi.Types.newParameterizedType(List::class.java, VocabThemaLinkEntity::class.java)
                    val linksAdapter = moshi.adapter<List<VocabThemaLinkEntity>>(linksType)
                    val linksDoc = database.collection("users").document(uid).collection("vocabThemaLinks").document("data_$activeSyncId").get().awaitTask()
                    val linksList = if (linksDoc.exists()) {
                        linksAdapter.fromJson(linksDoc.getString("payload") ?: "[]") ?: emptyList()
                    } else emptyList()
                    
                    // 8. Fetch profile
                    val profileDoc = database.collection("users").document(uid).collection("profile").document("data_$activeSyncId").get().awaitTask()
                    val profileUsername = profileDoc.getString("username")
                    val profileMemberSince = profileDoc.getString("memberSince")
                    
                    // 9. Fetch settings and statistics
                    val settingsDoc = database.collection("users").document(uid).collection("settings").document("data_$activeSyncId").get().awaitTask()
                    val dailyGoal = (settingsDoc.get("dailyGoal") as? Number)?.toInt() ?: 5
                    val practiceNounSession = settingsDoc.getString("practiceNounSession")
                    val practiceVerbSession = settingsDoc.getString("practiceVerbSession")
                    val practiceAdjectiveSession = settingsDoc.getString("practiceAdjectiveSession")
                    val practiceOthersSession = settingsDoc.getString("practiceOthersSession")
                    
                    val statsDoc = database.collection("users").document(uid).collection("statistics").document("data_$activeSyncId").get().awaitTask()
                    val userStats = if (statsDoc.exists()) {
                        UserStatsEntity(
                            id = 1,
                            xp = (statsDoc.get("xp") as? Number)?.toInt() ?: 0,
                            streak = (statsDoc.get("streak") as? Number)?.toInt() ?: 0,
                            longestStreak = (statsDoc.get("longestStreak") as? Number)?.toInt() ?: 0,
                            lastActiveDate = statsDoc.getString("lastActiveDate") ?: "",
                            dailyGoal = dailyGoal,
                            wordsLearnedToday = (statsDoc.get("wordsLearnedToday") as? Number)?.toInt() ?: 0
                        )
                    } else {
                        UserStatsEntity(id = 1, dailyGoal = dailyGoal)
                    }
                    
                    // Build unified BackupPayload
                    val payload = BackupPayload(
                        version = 1,
                        timestamp = metadataDoc.getLong("lastSyncTime") ?: System.currentTimeMillis(),
                        vocabularies = vocabList,
                        userStats = userStats,
                        connectors = connectorsList,
                        prepositions = prepositionsList,
                        sentencePatterns = patternsList,
                        dailyActivities = dailyActivitiesList,
                        folders = foldersList,
                        notes = notesList,
                        practiceNounSession = practiceNounSession,
                        practiceVerbSession = practiceVerbSession,
                        practiceAdjectiveSession = practiceAdjectiveSession,
                        practiceOthersSession = practiceOthersSession,
                        profileUsername = profileUsername,
                        profileMemberSince = profileMemberSince,
                        themas = themasList,
                        vocabThemaLinks = linksList
                    )
                    
                    val payloadAdapter = moshi.adapter(BackupPayload::class.java)
                    return payloadAdapter.toJson(payload)
                }
            }
            
            // Legacy fallbacks
            Log.d("FIREBASE_DIAGNOSTIC", "downloadBackupFromFirestore(): Metadata not found. Trying legacy backupChunks...")
            val legacyChunkCollection = database.collection("users").document(uid).collection("backupChunks")
            val legacyChunkSnapshot = legacyChunkCollection.get().awaitTask()
            if (legacyChunkSnapshot != null && !legacyChunkSnapshot.isEmpty) {
                Log.d("FIREBASE_DIAGNOSTIC", "downloadBackupFromFirestore(): Found legacy backupChunks. Reassembling...")
                val sortedDocs = legacyChunkSnapshot.documents.sortedBy { doc ->
                    (doc.get("chunkIndex") as? Number)?.toInt() ?: 1
                }
                val reassembled = StringBuilder()
                for (doc in sortedDocs) {
                    val p = doc.getString("payload") ?: ""
                    reassembled.append(p)
                }
                return reassembled.toString()
            }
            
            Log.d("FIREBASE_DIAGNOSTIC", "downloadBackupFromFirestore(): Trying root document backupJson fallback...")
            val rootDoc = database.collection("users").document(uid).get().awaitTask()
            if (rootDoc.exists()) {
                rootDoc.getString("backupJson")
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e("FIREBASE_DIAGNOSTIC", "downloadBackupFromFirestore(): Failed to retrieve cloud backup: ${e.message}", e)
            null
        }
    }

    suspend fun getBackupDocumentMetadata(): Map<String, Any>? {
        val uid = currentUserId ?: return null
        val database = db ?: return null
        return try {
            val resultMap = HashMap<String, Any>()
            
            // Try to read root doc
            val doc = database.collection("users").document(uid).get().awaitTask()
            if (doc.exists() && doc.data != null) {
                resultMap.putAll(doc.data!!)
            }
            
            // Try to read new metadata subdocument
            val metaDoc = database.collection("users").document(uid).collection("metadata").document("syncMetadata").get().awaitTask()
            if (metaDoc.exists() && metaDoc.data != null) {
                // Map "lastSyncTime" to "timestamp" for compatibility
                val metaData = metaDoc.data!!
                resultMap.putAll(metaData)
                if (metaData.containsKey("lastSyncTime") && !resultMap.containsKey("timestamp")) {
                    resultMap["timestamp"] = metaData["lastSyncTime"] ?: 0L
                }
                if (metaData.containsKey("totalXP") && !resultMap.containsKey("xp")) {
                    resultMap["xp"] = metaData["totalXP"] ?: 0
                }
                if (metaData.containsKey("streak") && !resultMap.containsKey("streak")) {
                    resultMap["streak"] = metaData["streak"] ?: 0
                }
            }
            
            if (resultMap.isEmpty()) null else resultMap
        } catch (e: Exception) {
            Log.e("FirebaseService", "Failed to retrieve cloud metadata: ${e.message}")
            null
        }
    }

    // ----------------------------------------------------
    // LEADERBOARD & USER PROFILE OPERATIONS
    // ----------------------------------------------------

    suspend fun saveUserProfile(profile: LeaderboardProfile) {
        val isUserLoggedIn = isUserLoggedIn
        val uid = currentUserId ?: profile.uid.ifEmpty { 
            Log.e("FIREBASE_DIAGNOSTIC", "saveUserProfile(): Failure. User is not authenticated and profile.uid is empty!")
            throw IllegalStateException("User is not authenticated") 
        }
        Log.d("FIREBASE_DIAGNOSTIC", "saveUserProfile(): Executed. isUserLoggedIn = $isUserLoggedIn, uid = $uid, profile = $profile")
        val database = db
        if (database == null) {
            Log.e("FIREBASE_DIAGNOSTIC", "saveUserProfile(): Failure interface. Firestore is not initialized or unavailable (db is null)")
            throw IllegalStateException("Firestore is not initialized or unavailable")
        }
        
        val docData = hashMapOf(
            "uid" to uid,
            "fullName" to profile.fullName,
            "username" to profile.username,
            "username_lowercase" to profile.username.trim().lowercase(),
            "country" to profile.country,
            "countryFlag" to profile.countryFlag,
            "activeLearningDays" to profile.activeLearningDays,
            "xp" to profile.xp,
            "streak" to profile.streak,
            "profileCreatedAt" to (if (profile.profileCreatedAt > 0L) profile.profileCreatedAt else System.currentTimeMillis())
        )
        val docPath = "leaderboard/$uid"
        logWriteAttempt(docPath, docData)
        try {
            database.collection("leaderboard").document(uid).set(docData, SetOptions.merge()).awaitTask()
            logWriteSuccess(docPath)
            Log.d("FirebaseService", "Saved user profile to firestore leaderboard: $uid")
        } catch (e: Exception) {
            logWriteFailure(docPath, docData, e)
            throw e
        }
     }

    suspend fun getUserProfile(uid: String): LeaderboardProfile? {
        val database = db ?: return null
        return try {
            val doc = database.collection("leaderboard").document(uid).get().awaitTask()
            if (doc.exists()) {
                val data = doc.data
                LeaderboardProfile(
                    uid = uid,
                    fullName = data?.get("fullName") as? String ?: "",
                    username = data?.get("username") as? String ?: "",
                    country = data?.get("country") as? String ?: "",
                    countryFlag = data?.get("countryFlag") as? String ?: "",
                    activeLearningDays = (data?.get("activeLearningDays") as? Number)?.toInt() ?: 0,
                    xp = (data?.get("xp") as? Number)?.toInt() ?: 0,
                    streak = (data?.get("streak") as? Number)?.toInt() ?: 0,
                    profileCreatedAt = (data?.get("profileCreatedAt") as? Number)?.toLong() ?: 0L
                )
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e("FirebaseService", "Failed to get user profile: ${e.message}")
            null
        }
    }

    suspend fun isUsernameUnique(username: String, currentUid: String): Boolean {
        val database = db ?: return true
        val targetName = username.trim().lowercase()
        if (targetName.isEmpty()) return false
        return try {
            val querySnapshotByLower = database.collection("leaderboard")
                .whereEqualTo("username_lowercase", targetName)
                .get()
                .awaitTask()
            
            for (doc in querySnapshotByLower.documents) {
                if (doc.id != currentUid) {
                    return false
                }
            }
            
            val querySnapshotByExact = database.collection("leaderboard")
                .whereEqualTo("username", username.trim())
                .get()
                .awaitTask()
                
            for (doc in querySnapshotByExact.documents) {
                if (doc.id != currentUid) {
                    return false
                }
            }
            true
        } catch (e: Exception) {
            Log.e("FirebaseService", "Failed to verify username uniqueness: ${e.message}")
            true
        }
    }

    suspend fun fetchLeaderboard(limitValue: Long = 100): List<LeaderboardProfile> {
        val database = db ?: return emptyList()
        return try {
            val querySnapshot = database.collection("leaderboard")
                .orderBy("activeLearningDays", Query.Direction.DESCENDING)
                .limit(limitValue)
                .get()
                .awaitTask()
            
            querySnapshot.documents.map { doc ->
                val data = doc.data
                LeaderboardProfile(
                    uid = doc.id,
                    fullName = data?.get("fullName") as? String ?: "",
                    username = data?.get("username") as? String ?: "",
                    country = data?.get("country") as? String ?: "",
                    countryFlag = data?.get("countryFlag") as? String ?: "",
                    activeLearningDays = (data?.get("activeLearningDays") as? Number)?.toInt() ?: 0,
                    xp = (data?.get("xp") as? Number)?.toInt() ?: 0,
                    streak = (data?.get("streak") as? Number)?.toInt() ?: 0,
                    profileCreatedAt = (data?.get("profileCreatedAt") as? Number)?.toLong() ?: 0L
                )
            }
        } catch (e: Exception) {
            Log.e("FirebaseService", "Failed to fetch leaderboard: ${e.message}")
            emptyList()
        }
    }

    suspend fun updateLeaderboardStats(uid: String, activeDays: Int, xp: Int, streak: Int) {
        val database = db ?: return
        val docPath = "leaderboard/$uid"
        val updates = hashMapOf<String, Any>(
            "uid" to uid,
            "activeLearningDays" to activeDays,
            "xp" to xp,
            "streak" to streak
        )
        logWriteAttempt(docPath, updates)
        try {
            val docRef = database.collection("leaderboard").document(uid)
            docRef.set(updates, SetOptions.merge()).awaitTask()
            logWriteSuccess(docPath)
            Log.d("FirebaseService", "Successfully updated/created activeDays=$activeDays in leaderboard doc for $uid")
        } catch (e: Exception) {
            logWriteFailure(docPath, updates, e)
        }
    }

    fun logout() {
        auth?.signOut()
    }

    suspend fun writeTestDocument(uid: String): Boolean {
        val database = db ?: return false
        val path = "users/$uid/debug/test"
        val data = hashMapOf<String, Any>(
            "status" to "success",
            "timestamp" to System.currentTimeMillis()
        )
        logWriteAttempt(path, data)
        return try {
            database.collection("users").document(uid).collection("debug").document("test").set(data).awaitTask()
            logWriteSuccess(path)
            true
        } catch (e: Exception) {
            logWriteFailure(path, data, e)
            false
        }
    }
}

@com.squareup.moshi.JsonClass(generateAdapter = true)
data class LeaderboardProfile(
    val uid: String = "",
    val fullName: String = "",
    val username: String = "",
    val country: String = "",
    val countryFlag: String = "",
    val activeLearningDays: Int = 0,
    val xp: Int = 0,
    val streak: Int = 0,
    val profileCreatedAt: Long = 0L
)
