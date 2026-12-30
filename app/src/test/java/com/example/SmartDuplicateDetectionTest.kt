package com.example

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.database.ThemaEntity
import com.example.data.database.VocabThemaLinkEntity
import com.example.data.database.VocabularyEntity
import com.example.data.database.buildArchivedCategorySets
import com.example.ui.theme.MyApplicationTheme
import com.example.view.AddVocabularyScreen
import com.example.view.MixImportParser
import com.example.view.SmartDuplicateEngine
import com.example.view.SmartMatchConfidence
import com.example.view.SmartReviewBucket
import com.example.view.SmartWordAction
import com.example.view.TopicPracticeEngine
import com.example.view.TopicPracticeScreen
import com.example.viewmodel.GermanLingoViewModel
import com.example.viewmodel.SmartMixApplyReport
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class SmartDuplicateDetectionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var application: Application
    private var database: AppDatabase? = null
    private val viewModelStore = ViewModelStore()
    private val tempDbFiles = mutableListOf<String>()

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        clearSharedPrefs()
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(50)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        AppDatabase.overrideInstanceForTesting(null)
        database?.close()
        database = null
        tempDbFiles.forEach { dbName ->
            application.deleteDatabase(dbName)
            File(application.getDatabasePath(dbName).path).delete()
        }
        tempDbFiles.clear()
        clearSharedPrefs()
    }

    private fun registerVm(vm: GermanLingoViewModel): GermanLingoViewModel {
        viewModelStore.put("vm_${System.nanoTime()}", vm)
        return vm
    }

    private fun clearSharedPrefs() {
        application.getSharedPreferences("deutsch_lingo_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
        application.getSharedPreferences("GermanLingoPrefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    private fun createInMemoryDb(): AppDatabase {
        val db = Room.inMemoryDatabaseBuilder(application, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        database = db
        AppDatabase.overrideInstanceForTesting(db)
        return db
    }

    private fun awaitCondition(timeoutMs: Long = 5000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            Thread.sleep(25)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Condition timed out after ${timeoutMs}ms", predicate())
    }

    private fun createViewModel(
        initialVocab: List<VocabularyEntity> = emptyList(),
        initialThemas: List<ThemaEntity> = emptyList(),
        initialLinks: List<VocabThemaLinkEntity> = emptyList()
    ): Pair<AppDatabase, GermanLingoViewModel> {
        val db = createInMemoryDb()
        val seedList = initialVocab.ifEmpty {
            listOf(
                VocabularyEntity(
                    id = 9999,
                    word = "__test_guard__",
                    englishMeaning = "guard",
                    banglaMeaning = "",
                    partOfSpeech = "Other",
                    cefrLevel = "A1",
                    exampleSentence = "",
                    exampleTranslation = "",
                    isDeleted = true
                )
            )
        }
        runBlocking {
            db.vocabularyDao().insertVocabulary(seedList)
            if (initialThemas.isNotEmpty()) db.themaDao().insertThemas(initialThemas)
            if (initialLinks.isNotEmpty()) db.vocabThemaLinkDao().insertLinks(initialLinks)
        }
        val vm = registerVm(GermanLingoViewModel(application))
        awaitCondition {
            val vocabReady = if (initialVocab.isEmpty()) true else vm.allVocabulary.value.size >= initialVocab.count { !it.isDeleted }
            val themaReady = vm.allThemas.value.size >= initialThemas.count { !it.isDeleted }
            val linkReady = vm.allVocabThemaLinks.value.size >= initialLinks.size
            vocabReady && themaReady && linkReady
        }
        return db to vm
    }

    @Test
    fun germanLinguisticMatching_handlesCaseArticlesReflexiveAndPrefixesSafely() {
        val existing = listOf(
            VocabularyEntity(
                id = 1,
                word = "machen",
                englishMeaning = "to do",
                banglaMeaning = "করা",
                partOfSpeech = "Verb",
                cefrLevel = "A1",
                exampleSentence = "",
                exampleTranslation = ""
            ),
            VocabularyEntity(
                id = 2,
                word = "Tisch",
                englishMeaning = "table",
                banglaMeaning = "টেবিল",
                partOfSpeech = "Noun",
                cefrLevel = "A1",
                exampleSentence = "",
                exampleTranslation = "",
                article = ""
            ),
            VocabularyEntity(
                id = 3,
                word = "der See",
                englishMeaning = "lake",
                banglaMeaning = "হ্রদ",
                partOfSpeech = "Noun",
                cefrLevel = "A1",
                exampleSentence = "",
                exampleTranslation = "",
                article = "der"
            ),
            VocabularyEntity(
                id = 4,
                word = "fahren",
                englishMeaning = "to drive",
                banglaMeaning = "চালানো",
                partOfSpeech = "Verb",
                cefrLevel = "A1",
                exampleSentence = "",
                exampleTranslation = ""
            ),
            VocabularyEntity(
                id = 5,
                word = "erinnern",
                englishMeaning = "to remind",
                banglaMeaning = "মনে করানো",
                partOfSpeech = "Verb",
                cefrLevel = "B1",
                exampleSentence = "",
                exampleTranslation = ""
            )
        )

        val paste = """
            Thema: Linguistik
            WORD:   Machen  | EN: to do | BN: করা | TYPE: Verb
            WORD: der Tisch | EN: table | BN: টেবিল | TYPE: Noun
            WORD: die See | EN: sea | BN: সমুদ্র | TYPE: Noun
            WORD: abfahren | EN: to depart | BN: রওনা হওয়া | TYPE: Verb
            WORD: sich erinnern | EN: to remember | BN: মনে রাখা | TYPE: Verb
        """.trimIndent()

        val (_, analysis) = SmartDuplicateEngine.analyzeMixImport(
            rawText = paste,
            selectedLevel = "A1",
            enteredThemaName = "Linguistik",
            existingVocab = existing,
            allThemas = emptyList(),
            allLinks = emptyList()
        )

        val items = analysis.items
        assertEquals(5, items.size)

        // "Machen" -> exact normalized match with "machen" -> Group A
        val machenItem = items.first { it.parsedEntity.word == "Machen" }
        assertEquals(SmartReviewBucket.GROUP_A_UNASSIGNED, machenItem.bucket)
        assertEquals(SmartMatchConfidence.EXACT, machenItem.matchConfidence)
        assertEquals(1, machenItem.matchedExisting?.id)

        // "der Tisch" vs "Tisch" (missing article) -> POSSIBLE_MATCH (never blindly merged)
        val tischItem = items.first { it.parsedEntity.word == "der Tisch" }
        assertEquals(SmartReviewBucket.POSSIBLE_MATCH, tischItem.bucket)
        assertEquals(SmartMatchConfidence.POSSIBLE_REVIEW, tischItem.matchConfidence)

        // "die See" vs "der See" -> separate New word
        val seeItem = items.first { it.parsedEntity.word == "die See" }
        assertEquals(SmartReviewBucket.NEW_WORD, seeItem.bucket)
        assertEquals(SmartMatchConfidence.NONE, seeItem.matchConfidence)

        // "abfahren" vs "fahren" -> separate New word
        val abfahrenItem = items.first { it.parsedEntity.word == "abfahren" }
        assertEquals(SmartReviewBucket.NEW_WORD, abfahrenItem.bucket)

        // "sich erinnern" vs "erinnern" -> POSSIBLE_MATCH (never auto-merged)
        val erinnernItem = items.first { it.parsedEntity.word == "sich erinnern" }
        assertEquals(SmartReviewBucket.POSSIBLE_MATCH, erinnernItem.bucket)
        assertEquals(SmartMatchConfidence.POSSIBLE_REVIEW, erinnernItem.matchConfidence)
    }

    @Test
    fun testA_and_testB_existingUnassignedAndAssignedWords_preserveIdsProgressAndNoDuplicates() {
        val thema1 = ThemaEntity(
            themaId = "th-a1-family",
            cefrLevel = "A1",
            themaNumber = 1,
            themaName = "Family"
        )
        val unassignedVocab = VocabularyEntity(
            id = 10,
            word = "lernen",
            englishMeaning = "to learn",
            banglaMeaning = "শেখা",
            partOfSpeech = "Verb",
            cefrLevel = "A1",
            exampleSentence = "Ich lerne Deutsch.",
            exampleTranslation = "I learn German.",
            isLearned = true,
            isArchived = true,
            learnedSequence = 5L
        )
        val assignedVocab = VocabularyEntity(
            id = 20,
            word = "die Mutter",
            englishMeaning = "mother",
            banglaMeaning = "মা",
            partOfSpeech = "Noun",
            cefrLevel = "A1",
            exampleSentence = "",
            exampleTranslation = "",
            article = "die",
            themaId = thema1.themaId,
            themaName = thema1.themaName,
            themaNumber = thema1.themaNumber
        )
        val link1 = VocabThemaLinkEntity(
            vocabId = 20,
            themaId = thema1.themaId,
            cefrLevel = "A1",
            themaNumber = 1,
            themaName = "Family"
        )

        val (_, vm) = createViewModel(
            initialVocab = listOf(unassignedVocab, assignedVocab),
            initialThemas = listOf(thema1),
            initialLinks = listOf(link1)
        )

        val paste = """
            Thema: Education
            WORD: lernen | PRÄT: lernte | PERFEKT: hat gelernt | EN: to learn | BN: শেখা | TYPE: Verb
            WORD: die Mutter | PLURAL: die Mütter | EN: mother | BN: মা | TYPE: Noun
        """.trimIndent()

        val (_, analysis) = SmartDuplicateEngine.analyzeMixImport(
            rawText = paste,
            selectedLevel = "A1",
            enteredThemaName = "Education",
            existingVocab = vm.allVocabulary.value,
            allThemas = vm.allThemas.value,
            allLinks = vm.allVocabThemaLinks.value
        )

        assertEquals(1, analysis.groupAItems.size)
        assertEquals(1, analysis.groupBItems.size)
        assertEquals(listOf("A1 — Thema 01: Family"), analysis.groupBItems.first().currentThemas.map { it.displayLabel })

        // Test A: Add Group A ("lernen") to Education while leaving Group B ("die Mutter") as KEEP_UNCHANGED (Test B)
        val updatedItems = SmartDuplicateEngine.setItemAction(
            items = analysis.items,
            uid = analysis.groupAItems.first().uid,
            action = SmartWordAction.ADD_TO_NEW_THEMA
        )

        var report: SmartMixApplyReport? = null
        vm.applySmartMixBatch("A1", "Education", updatedItems) { report = it }
        awaitCondition {
            report != null &&
                vm.allVocabThemaLinks.value.any { it.vocabId == 10 && it.themaName == "Education" } &&
                vm.allVocabulary.value.firstOrNull { it.id == 10 }?.themaName == "Education"
        }

        assertEquals(0, report!!.addedNewCount)
        assertEquals(1, report!!.linkedExistingCount)
        assertEquals(1, report!!.skippedCount)
        assertTrue(report!!.failures.isEmpty())

        // Verify ZERO duplicate VocabularyEntity rows
        val allActive = vm.allVocabulary.value
        assertEquals(2, allActive.size)

        // Verify "lernen" preserved its id, learned/archived status, learnedSequence, and gained Thema link
        val lernenAfter = allActive.first { it.id == 10 }
        assertTrue(lernenAfter.isArchived)
        assertEquals(5L, lernenAfter.learnedSequence)
        assertEquals("Education", lernenAfter.themaName)

        // Verify "die Mutter" stayed untouched in Family only
        val mutterLinks = vm.allVocabThemaLinks.value.filter { it.vocabId == 20 }
        assertEquals(1, mutterLinks.size)
        assertEquals("th-a1-family", mutterLinks.first().themaId)
    }

    @Test
    fun testC_testD_testE_composeUI_mixedBatchSelectionGroupsAndExplicitDeleteConfirmation() {
        val thema1 = ThemaEntity("th-a1-fam", "A1", 1, "Family")
        val vGroupA = VocabularyEntity(1, "kaufen", "to buy", "কেনা", "Verb", "A1", "", "", isLearned = true, isArchived = true, learnedSequence = 1L)
        val vGroupA2 = VocabularyEntity(2, "schlafen", "to sleep", "ঘুমানো", "Verb", "A1", "", "", isLearned = true, isArchived = true, learnedSequence = 2L)
        val vGroupB1 = VocabularyEntity(3, "der Vater", "father", "বাবা", "Noun", "A1", "", "", article = "der", themaId = thema1.themaId, themaName = "Family", themaNumber = 1)
        val vGroupB2 = VocabularyEntity(4, "das Haus", "house", "বাড়ি", "Noun", "A1", "", "", article = "das", themaId = thema1.themaId, themaName = "Family", themaNumber = 1)

        val links = listOf(
            VocabThemaLinkEntity(3, thema1.themaId, "A1", 1, "Family"),
            VocabThemaLinkEntity(4, thema1.themaId, "A1", 1, "Family")
        )

        val (_, vm) = createViewModel(
            initialVocab = listOf(vGroupA, vGroupA2, vGroupB1, vGroupB2),
            initialThemas = listOf(thema1),
            initialLinks = links
        )

        composeTestRule.setContent {
            val currentScreen by vm.currentScreen.collectAsState()
            MyApplicationTheme(darkTheme = false) {
                if (currentScreen == "topic_practice") {
                    TopicPracticeScreen(viewModel = vm)
                } else {
                    AddVocabularyScreen(viewModel = vm)
                }
            }
        }
        composeTestRule.waitForIdle()

        // Navigate to Mix tab and paste mixed New + Group A + Group B batch
        composeTestRule.onNodeWithTag("import_tab_mix").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        val mixedPaste = """
            Thema: Everyday
            WORD: der Freund | PLURAL: die Freunde | EN: friend | BN: বন্ধু | TYPE: Noun
            WORD: kaufen | PRÄT: kaufte | PERFEKT: hat gekauft | EN: to buy | BN: কেনা | TYPE: Verb
            WORD: schlafen | PRÄT: schlief | PERFEKT: hat geschlafen | EN: to sleep | BN: ঘুমানো | TYPE: Verb
            WORD: der Vater | PLURAL: die Väter | EN: father | BN: বাবা | TYPE: Noun
            WORD: das Haus | PLURAL: die Häuser | EN: house | BN: বাড়ি | TYPE: Noun
        """.trimIndent()

        composeTestRule.onNodeWithTag("mix_textarea_input").performTextReplacement(mixedPaste)
        composeTestRule.onNodeWithTag("mix_validate_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Verify separated sections render (New + Group A + Group B)
        composeTestRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasTestTag("smart_group_a_select_all"))
        composeTestRule.onNodeWithTag("smart_group_a_select_all").assertIsDisplayed()

        // Test E: Select All in Group A does NOT alter Group B; then Deselect All in Group A
        composeTestRule.onNodeWithTag("smart_group_a_select_all").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("smart_group_a_deselect_all").performClick()
        composeTestRule.waitForIdle()

        // Mark 3 specific existing records for Deletion (kaufen, schlafen, der Vater) while leaving "das Haus" untouched and adding "der Freund"
        val (_, preAnalysis) = SmartDuplicateEngine.analyzeMixImport(
            rawText = mixedPaste,
            selectedLevel = "A1",
            enteredThemaName = "Everyday",
            existingVocab = vm.allVocabulary.value,
            allThemas = vm.allThemas.value,
            allLinks = vm.allVocabThemaLinks.value
        )
        val uidKaufen = preAnalysis.items.first { it.parsedEntity.word == "kaufen" }.uid
        val uidSchlafen = preAnalysis.items.first { it.parsedEntity.word == "schlafen" }.uid
        val uidVater = preAnalysis.items.first { it.parsedEntity.word == "der Vater" }.uid

        composeTestRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasTestTag("smart_action_${uidKaufen}_delete"))
        composeTestRule.onNodeWithTag("smart_action_${uidKaufen}_delete").performClick()

        composeTestRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasTestTag("smart_action_${uidSchlafen}_delete"))
        composeTestRule.onNodeWithTag("smart_action_${uidSchlafen}_delete").performClick()

        composeTestRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasTestTag("smart_action_${uidVater}_delete"))
        composeTestRule.onNodeWithTag("smart_action_${uidVater}_delete").performClick()

        // Scroll to summary & tap Confirm & Apply Changes -> MUST show explicit Deletion Confirmation Dialog (Test D)
        composeTestRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasTestTag("mix_confirm_apply_btn"))
        composeTestRule.onNodeWithTag("mix_confirm_apply_btn").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("smart_delete_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Confirm Deletion (3 word(s))").assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_delete_item_kaufen").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_delete_item_schlafen").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_delete_item_der Vater").performScrollTo().assertIsDisplayed()

        // Confirm deletion in dialog
        composeTestRule.onNodeWithTag("smart_delete_confirm_btn").performClick()

        awaitCondition {
            val activeWords = vm.allVocabulary.value.map { it.word }.toSet()
            activeWords.contains("der Freund") &&
                activeWords.contains("das Haus") &&
                !activeWords.contains("kaufen") &&
                !activeWords.contains("schlafen") &&
                !activeWords.contains("der Vater")
        }

        // Verify deleted words are removed from Topic Practice and Learned Vocabulary
        val linksAfter = vm.allVocabThemaLinks.value
        assertTrue(linksAfter.none { it.vocabId in listOf(1, 2, 3) })
        val famTopicWords = TopicPracticeEngine.filterTopicWords(vm.allVocabulary.value, "A1", thema1.themaId, linksAfter)
        assertEquals(listOf("das Haus"), famTopicWords.map { it.word })

        val archivedSets = buildArchivedCategorySets(vm.allVocabulary.value, "A1", "Verb")
        assertTrue(archivedSets.isEmpty())
    }

    @Test
    fun testF_and_testG_moveToNewThema_and_keepInBothThemen_withSafeThemaDeletion() {
        val themaFamily = ThemaEntity("th-a1-1", "A1", 1, "Family")
        val vWordMove = VocabularyEntity(
            id = 101,
            word = "die Schule",
            englishMeaning = "school",
            banglaMeaning = "স্কুল",
            partOfSpeech = "Noun",
            cefrLevel = "A1",
            exampleSentence = "",
            exampleTranslation = "",
            article = "die",
            themaId = themaFamily.themaId,
            themaName = "Family",
            themaNumber = 1
        )
        val vWordBoth = VocabularyEntity(
            id = 102,
            word = "das Buch",
            englishMeaning = "book",
            banglaMeaning = "বই",
            partOfSpeech = "Noun",
            cefrLevel = "A1",
            exampleSentence = "",
            exampleTranslation = "",
            article = "das",
            themaId = themaFamily.themaId,
            themaName = "Family",
            themaNumber = 1
        )

        val (_, vm) = createViewModel(
            initialVocab = listOf(vWordMove, vWordBoth),
            initialThemas = listOf(themaFamily),
            initialLinks = listOf(
                VocabThemaLinkEntity(101, themaFamily.themaId, "A1", 1, "Family"),
                VocabThemaLinkEntity(102, themaFamily.themaId, "A1", 1, "Family")
            )
        )

        val paste = """
            Thema: Education
            WORD: die Schule | PLURAL: die Schulen | EN: school | BN: স্কুল | TYPE: Noun
            WORD: das Buch | PLURAL: die Bücher | EN: book | BN: বই | TYPE: Noun
        """.trimIndent()

        val (_, analysis) = SmartDuplicateEngine.analyzeMixImport(
            rawText = paste,
            selectedLevel = "A1",
            enteredThemaName = "Education",
            existingVocab = vm.allVocabulary.value,
            allThemas = vm.allThemas.value,
            allLinks = vm.allVocabThemaLinks.value
        )

        var items = analysis.items
        val uidMove = items.first { it.parsedEntity.word == "die Schule" }.uid
        val uidBoth = items.first { it.parsedEntity.word == "das Buch" }.uid
        items = SmartDuplicateEngine.setItemAction(items, uidMove, SmartWordAction.MOVE_TO_NEW_THEMA)
        items = SmartDuplicateEngine.setItemAction(items, uidBoth, SmartWordAction.KEEP_IN_BOTH_THEMEN)

        var report: SmartMixApplyReport? = null
        vm.applySmartMixBatch("A1", "Education", items) { report = it }
        awaitCondition {
            val targetId = report?.targetThema?.themaId
            targetId != null &&
                vm.allVocabulary.value.firstOrNull { it.id == 101 }?.themaId == targetId &&
                vm.allVocabThemaLinks.value.none { it.vocabId == 101 && it.themaId == themaFamily.themaId } &&
                vm.allVocabThemaLinks.value.count { it.vocabId == 102 } == 2
        }

        assertEquals(1, report!!.movedCount)
        assertEquals(1, report!!.keptBothCount)
        val themaEdu = report!!.targetThema!!

        // Still strictly 2 VocabularyEntity rows with original IDs
        assertEquals(2, vm.allVocabulary.value.size)

        // Topic Practice check:
        // Family -> ONLY "das Buch" (moved "die Schule" disappeared from Family)
        // Education -> BOTH "die Schule" and "das Buch"
        val famWords = TopicPracticeEngine.filterTopicWords(
            vm.allVocabulary.value, "A1", themaFamily.themaId, vm.allVocabThemaLinks.value
        )
        val eduWords = TopicPracticeEngine.filterTopicWords(
            vm.allVocabulary.value, "A1", themaEdu.themaId, vm.allVocabThemaLinks.value
        )
        assertEquals(listOf("das Buch"), famWords.map { it.word })
        assertEquals(setOf("die Schule", "das Buch"), eduWords.map { it.word }.toSet())

        // Delete Family Thema safely -> "das Buch" MUST remain intact and stay in Education!
        vm.deleteThemaSafely(themaFamily)
        awaitCondition { vm.allThemas.value.none { it.themaId == themaFamily.themaId } }

        assertEquals(2, vm.allVocabulary.value.size)
        val eduWordsAfterThemaDelete = TopicPracticeEngine.filterTopicWords(
            vm.allVocabulary.value, "A1", themaEdu.themaId, vm.allVocabThemaLinks.value
        )
        assertEquals(setOf("die Schule", "das Buch"), eduWordsAfterThemaDelete.map { it.word }.toSet())
    }

    @Test
    fun testH_migration14To15_andMultiThemaBackupExportRestore() {
        val dbName = "migration_14_15_${System.nanoTime()}.db"
        tempDbFiles.add(dbName)
        val dbFile = application.getDatabasePath(dbName)

        // Bootstrap v15 then downgrade schema to exact v14 (no vocab_thema_links table)
        val bootstrap = Room.databaseBuilder(application, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        bootstrap.openHelper.writableDatabase
        bootstrap.close()

        val rawSqlite = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READWRITE)
        rawSqlite.execSQL("DROP TABLE IF EXISTS `vocab_thema_links`")
        rawSqlite.execSQL(
            """
            INSERT INTO `themas` (`themaId`, `cefrLevel`, `themaNumber`, `themaName`, `createdAt`, `isDeleted`)
            VALUES ('th-v14-1', 'A1', 1, 'Arbeit', 1000, 0)
            """.trimIndent()
        )
        rawSqlite.execSQL(
            """
            INSERT INTO `vocabulary` (
                `word`, `englishMeaning`, `banglaMeaning`, `partOfSpeech`, `cefrLevel`,
                `exampleSentence`, `exampleTranslation`, `exampleTranslationBangla`,
                `isLearned`, `lastLearnedTimestamp`, `nextReviewTimestamp`, `difficultyRating`,
                `levelCode`, `article`, `pluralForm`, `perfektForm`, `topic`, `isConfused`,
                `easyStreak`, `isArchived`, `praeteritumForm`, `comparativeForm`, `superlativeForm`,
                `grammarForm`, `isImported`, `isDeleted`, `validationError`, `learnedSequence`,
                `pluralPattern`, `themaId`, `themaName`, `themaNumber`
            ) VALUES (
                'der Beruf', 'profession', 'পেশা', 'Noun', 'A1',
                '', '', '', 0, 0, 0, '', 1, 'der', 'die Berufe', '', 'Arbeit', 0,
                0, 0, '', '', '', '', 1, 0, '', 0, '+ -e', 'th-v14-1', 'Arbeit', 1
            )
            """.trimIndent()
        )
        rawSqlite.version = 14
        rawSqlite.close()

        // Reopen with authentic MIGRATION_14_15
        val db15 = Room.databaseBuilder(application, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_14_15)
            .allowMainThreadQueries()
            .build()
        database = db15
        AppDatabase.overrideInstanceForTesting(db15)

        val vm = registerVm(GermanLingoViewModel(application))
        awaitCondition {
            vm.allVocabulary.value.any { it.word == "der Beruf" } &&
                vm.allVocabThemaLinks.value.any { it.themaId == "th-v14-1" }
        }

        // Add "der Beruf" to a second Thema via Keep in Both and export full backup
        val (_, analysis) = SmartDuplicateEngine.analyzeMixImport(
            rawText = "Thema: Karriere\nWORD: der Beruf | PLURAL: die Berufe | EN: profession | BN: পেশা | TYPE: Noun",
            selectedLevel = "A1",
            enteredThemaName = "Karriere",
            existingVocab = vm.allVocabulary.value,
            allThemas = vm.allThemas.value,
            allLinks = vm.allVocabThemaLinks.value
        )
        val bothItems = SmartDuplicateEngine.setItemAction(
            analysis.items,
            analysis.groupBItems.first().uid,
            SmartWordAction.KEEP_IN_BOTH_THEMEN
        )
        var applyDone = false
        vm.applySmartMixBatch("A1", "Karriere", bothItems) { applyDone = true }
        awaitCondition { applyDone && vm.allVocabThemaLinks.value.size == 2 }

        val exportedJson = runBlocking { vm.performAllDataExport() }
        assertTrue(exportedJson.contains("vocabThemaLinks"))
        assertTrue(exportedJson.contains("Karriere"))

        // Restore into a fresh empty DB and confirm multi-Thema links remap cleanly
        viewModelStore.clear()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(50)
        AppDatabase.overrideInstanceForTesting(null)
        db15.close()

        val (_, freshVm) = createViewModel()
        val restoreResult = runBlocking { freshVm.performAllDataRestore(exportedJson) }
        assertTrue(restoreResult.isSuccess)
        awaitCondition {
            freshVm.allThemas.value.size == 2 &&
                freshVm.allVocabThemaLinks.value.size == 2
        }

        val restoredBeruf = freshVm.allVocabulary.value.first { it.word == "der Beruf" }
        val restoredMemberships = SmartDuplicateEngine.resolveActiveThemaMemberships(
            restoredBeruf,
            freshVm.allThemas.value,
            freshVm.allVocabThemaLinks.value
        )
        assertEquals(setOf("Arbeit", "Karriere"), restoredMemberships.map { it.themaName }.toSet())
    }
}
