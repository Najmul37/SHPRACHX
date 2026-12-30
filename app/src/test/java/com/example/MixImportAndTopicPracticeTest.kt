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
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.database.VocabularyEntity
import com.example.data.database.buildArchivedCategorySets
import com.example.data.database.formatSerialNumber
import com.example.ui.theme.MyApplicationTheme
import com.example.view.AddVocabularyScreen
import com.example.view.MixImportParser
import com.example.view.NounHelper
import com.example.view.PracticeSelectionScreen
import com.example.view.TopicAdjectiveConfig
import com.example.view.TopicPracticeEngine
import com.example.view.TopicPracticeScreen
import com.example.view.TopicVerbConfig
import com.example.viewmodel.GermanLingoViewModel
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
class MixImportAndTopicPracticeTest {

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

    /**
     * Inserts an optional deleted sentinel word when [initialVocab] is empty so
     * [GermanLingoViewModel.checkAndPopulateDatabase] does not inject 40 default seed words during tests.
     */
    private fun createViewModel(initialVocab: List<VocabularyEntity> = emptyList()): Pair<AppDatabase, GermanLingoViewModel> {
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
        runBlocking { db.vocabularyDao().insertVocabulary(seedList) }
        val vm = registerVm(GermanLingoViewModel(application))
        awaitCondition {
            val activeCount = vm.allVocabulary.value.size
            if (initialVocab.isEmpty()) true else activeCount >= initialVocab.size
        }
        return db to vm
    }

    @Test
    fun test1_mixImportParser_parsesAllTypesSingleAndMultiLineUmlautsDuplicatesAndErrors() {
        val existing = listOf(
            VocabularyEntity(
                id = 1,
                word = "der Tisch",
                englishMeaning = "table",
                banglaMeaning = "টেবিল",
                partOfSpeech = "Noun",
                cefrLevel = "A1",
                exampleSentence = "",
                exampleTranslation = "",
                article = "der"
            )
        )

        val rawInput = """
            Thema: Alltag & Straße

            WORD: die Straße
            PLURAL: die Straßen
            PATTERN: + -n
            EN: street
            BN: রাস্তা
            TYPE: Noun
            EXAMPLE: Die Straße ist breit. / The street is wide.

            WORD: das Wasser | PLURAL: No plural (usually uncountable) | EN: water | BN: পানি | TYPE: Noun | EXAMPLE: Kaltes Wasser schmeckt gut. / Cold water tastes good.

            WORD: der Zucker
            PLURAL: —
            EN: sugar
            BN: চিনি
            TYPE: Noun

            WORD: heißen | PRÄT: hieß | PERFEKT: hat geheißen | EN: to be called | BN: নাম হওয়া | GRAMMAR: Nom | TYPE: Verb

            WORD: groß
            COMPARATIVE: größer
            SUPERLATIVE: am größten
            EN: big
            BN: বড়
            TYPE: Adjective

            WORD: oft | EN: often | BN: প্রায়ই | TYPE: Adverb
            WORD: weil | EN: because | BN: কারণ | TYPE: Conjunction
            WORD: mit | EN: with | BN: সাথে | TYPE: Preposition
            WORD: während | EN: while | BN: যখন | TYPE: Conjunction / Preposition
            WORD: Hallo | EN: hello | BN: হ্যালো | TYPE: Other

            WORD: der Tisch | PLURAL: die Tische | EN: table | BN: টেবিল | TYPE: Noun
            WORD: die Straße | PLURAL: die Straßen | EN: street | BN: রাস্তা | TYPE: Noun

            WORD: brokenVerb
            EN: missing type and clues

            EN: missing headword
            TYPE: Other

            WORD: badTypeWord | EN: weird | TYPE: UnknownPos
        """.trimIndent()

        val result = MixImportParser.parseAndValidate(
            rawText = rawInput,
            selectedLevel = "A1",
            enteredThemaName = "",
            existingVocab = existing
        )

        assertEquals("Alltag & Straße", result.detectedThema)
        assertEquals("Alltag & Straße", result.effectiveThemaName)
        assertEquals(10, result.validRecords.size)
        assertEquals(2, result.duplicates.size)
        assertEquals(3, result.invalidRecords.size)

        // Verify exact canonical types
        assertEquals(3, result.typeCounts["Noun"])
        assertEquals(1, result.typeCounts["Verb"])
        assertEquals(1, result.typeCounts["Adjective"])
        assertEquals(1, result.typeCounts["Adverb"])
        assertEquals(1, result.typeCounts["Conjunction"])
        assertEquals(1, result.typeCounts["Preposition"])
        assertEquals(1, result.typeCounts["Conjunction / Preposition"])
        assertEquals(1, result.typeCounts["Other"])

        // Verify German umlauts / Eszett and Bengali preserved accurately
        val strasse = result.validRecords.first { it.word == "die Straße" }
        assertEquals("die", strasse.article)
        assertEquals("die Straßen", strasse.pluralForm)
        assertEquals("+ -n", strasse.pluralPattern)
        assertEquals("রাস্তা", strasse.banglaMeaning)
        assertEquals("Die Straße ist breit.", strasse.exampleSentence)
        assertEquals("The street is wide.", strasse.exampleTranslation)

        val heissen = result.validRecords.first { it.word == "heißen" }
        assertEquals("hieß", heissen.praeteritumForm)
        assertEquals("hat geheißen", heissen.perfektForm)
        assertEquals("Nom", heissen.grammarForm)

        // Verify uncountable / em-dash plural markers are preserved cleanly without "die —"
        val wasserInfo = NounHelper.getNounInfo(result.validRecords.first { it.word == "das Wasser" })
        assertEquals("No plural (usually uncountable)", wasserInfo.pluralForm)

        val zuckerInfo = NounHelper.getNounInfo(result.validRecords.first { it.word == "der Zucker" })
        assertEquals("—", zuckerInfo.pluralForm)
        assertFalse(zuckerInfo.pluralForm.startsWith("die "))

        // Verify duplicates catch both DB match ("der Tisch") and intra-batch duplicate ("die Straße")
        assertTrue(result.duplicates.any { it.entity.word == "der Tisch" && it.reason.contains("Already exists") })
        assertTrue(result.duplicates.any { it.entity.word == "die Straße" && it.reason.contains("within this Mix Import") })

        // Verify invalid entries report exact actionable reasons
        assertTrue(result.invalidRecords.any { it.wordPreview == "brokenVerb" && it.reason.contains("TYPE") })
        assertTrue(result.invalidRecords.any { it.reason.contains("WORD") })
        assertTrue(result.invalidRecords.any { it.wordPreview == "badTypeWord" && it.reason.contains("Unrecognized TYPE") })
    }

    @Test
    fun test2_perLevelThemaNumbering_independentPerLevelAppendAndSafeDeletion() {
        val (db, vm) = createViewModel()

        val sampleA1Alltag = MixImportParser.parseAndValidate(
            rawText = """
                WORD: der Korb | PLURAL: die Körbe | EN: basket | BN: ঝুড়ি | TYPE: Noun
                WORD: kaufen | PRÄT: kaufte | PERFEKT: hat gekauft | EN: to buy | BN: কেনা | TYPE: Verb
            """.trimIndent(),
            selectedLevel = "A1",
            enteredThemaName = "Alltag",
            existingVocab = emptyList()
        ).validRecords

        val sampleA1Reisen = MixImportParser.parseAndValidate(
            rawText = "WORD: der Zug | PLURAL: die Züge | EN: train | BN: ট্রেন | TYPE: Noun",
            selectedLevel = "A1",
            enteredThemaName = "Reisen",
            existingVocab = emptyList()
        ).validRecords

        val sampleA2Alltag = MixImportParser.parseAndValidate(
            rawText = "WORD: planen | PRÄT: plante | PERFEKT: hat geplant | EN: to plan | BN: পরিকল্পনা করা | TYPE: Verb",
            selectedLevel = "A2",
            enteredThemaName = "Alltag",
            existingVocab = emptyList()
        ).validRecords

        var savedA1T1Id = ""
        vm.saveMixImportBatch("A1", "Alltag", sampleA1Alltag) { savedA1T1Id = it.themaId }
        awaitCondition { vm.allThemas.value.size == 1 && vm.allVocabulary.value.size == 2 }

        vm.saveMixImportBatch("A1", "Reisen", sampleA1Reisen)
        awaitCondition { vm.allThemas.value.size == 2 && vm.allVocabulary.value.size == 3 }

        vm.saveMixImportBatch("A2", "Alltag", sampleA2Alltag)
        awaitCondition { vm.allThemas.value.size == 3 && vm.allVocabulary.value.size == 4 }

        val themas = vm.allThemas.value
        val a1T1 = themas.first { it.cefrLevel == "A1" && it.themaName == "Alltag" }
        val a1T2 = themas.first { it.cefrLevel == "A1" && it.themaName == "Reisen" }
        val a2T1 = themas.first { it.cefrLevel == "A2" && it.themaName == "Alltag" }

        assertEquals(1, a1T1.themaNumber)
        assertEquals(2, a1T2.themaNumber)
        assertEquals(1, a2T1.themaNumber)
        assertTrue(a1T1.themaId != a2T1.themaId)

        // Append extra word into existing A1 Thema 01
        val extraWord = MixImportParser.parseAndValidate(
            rawText = "WORD: frisch | EN: fresh | BN: তাজা | TYPE: Adjective",
            selectedLevel = "A1",
            enteredThemaName = "Alltag",
            existingVocab = vm.allVocabulary.value
        ).validRecords
        vm.saveMixImportBatch("A1", "Alltag", extraWord, targetExistingThemaId = savedA1T1Id)
        awaitCondition { vm.allVocabulary.value.size == 5 }

        // Still only 3 Themen, freshly appended word shares savedA1T1Id & number 1
        assertEquals(3, vm.allThemas.value.size)
        val frisch = vm.allVocabulary.value.first { it.word == "frisch" }
        assertEquals(savedA1T1Id, frisch.themaId)
        assertEquals(1, frisch.themaNumber)

        // Mark "der Korb" archived/learned to prove safe Thema deletion preserves Learned Vocabulary
        val korb = vm.allVocabulary.value.first { it.word == "der Korb" }
        vm.updateVocabularyWord(korb.copy(isLearned = true, isArchived = true, learnedSequence = 1L))
        awaitCondition { vm.allVocabulary.value.first { it.word == "der Korb" }.isArchived }

        // Safe Thema deletion removes Thema grouping only, leaving words intact
        vm.deleteThemaSafely(a1T1)
        awaitCondition {
            vm.allThemas.value.none { it.themaId == a1T1.themaId } &&
                vm.allVocabulary.value.first { it.word == "der Korb" }.themaId.isEmpty()
        }

        val deletedRow = runBlocking { db.themaDao().getThemaById(a1T1.themaId) }
        assertNotNull(deletedRow)
        assertTrue(deletedRow!!.isDeleted)

        val allVocabAfterDelete = vm.allVocabulary.value
        assertEquals(5, allVocabAfterDelete.count { !it.isDeleted })
        val korbAfter = allVocabAfterDelete.first { it.word == "der Korb" }
        assertTrue(korbAfter.isArchived)
        assertEquals("", korbAfter.themaId)
        assertEquals(0, korbAfter.themaNumber)

        // Remaining active A1 Thema shifts from 02 -> 01; next Thema created in A1 becomes 02
        val sampleA1Gesundheit = MixImportParser.parseAndValidate(
            rawText = "WORD: gesund | EN: healthy | BN: সুস্থ | TYPE: Adjective",
            selectedLevel = "A1",
            enteredThemaName = "Gesundheit",
            existingVocab = vm.allVocabulary.value
        ).validRecords
        vm.saveMixImportBatch("A1", "Gesundheit", sampleA1Gesundheit)
        awaitCondition { vm.allThemas.value.any { it.themaName == "Gesundheit" } }

        val remainingSorted = vm.allThemas.value
            .filter { it.cefrLevel.equals("A1", true) }
            .sortedBy { it.themaNumber }
        assertEquals(listOf(1, 2), remainingSorted.map { it.themaNumber })
        val a1TNew = vm.allThemas.value.first { it.themaName == "Gesundheit" }
        assertEquals(2, a1TNew.themaNumber)
    }

    @Test
    fun test3_topicPracticeEngine_strictIsolationDynamicOptionsAndCombinedQueue() {
        val sampleText = MixImportParser.getSampleMixTemplate()
        val a1Words = MixImportParser.parseAndValidate(sampleText, "A1", "", emptyList()).validRecords
            .mapIndexed { idx, v -> v.copy(id = idx + 1, themaId = "thema-a1-1", themaName = "Alltag & Einkaufen", themaNumber = 1) }

        val a2LeakWord = VocabularyEntity(
            id = 99,
            word = "die Konferenz",
            englishMeaning = "conference",
            banglaMeaning = "সম্মেলন",
            partOfSpeech = "Noun",
            cefrLevel = "A2",
            exampleSentence = "",
            exampleTranslation = "",
            article = "die",
            themaId = "thema-a1-1",
            themaName = "Alltag & Einkaufen",
            themaNumber = 1
        )
        val deletedWord = a1Words.first().copy(id = 100, word = "der Gelöschte", isDeleted = true)
        val combinedVocab = a1Words + a2LeakWord + deletedWord

        val filtered = TopicPracticeEngine.filterTopicWords(combinedVocab, "A1", "thema-a1-1")
        assertEquals(a1Words.size, filtered.size)
        assertTrue(filtered.none { it.cefrLevel != "A1" || it.isDeleted })

        val otherSubtypes = TopicPracticeEngine.getPresentOtherSubtypes(filtered)
        assertEquals(
            listOf("Adverb", "Conjunction", "Preposition", "Conjunction / Preposition", "Other"),
            otherSubtypes
        )

        val queue = TopicPracticeEngine.buildTopicQuestionQueue(
            themaWords = filtered,
            nounModes = setOf("ARTICLE", "TYPED"),
            verbConfig = TopicVerbConfig(modes = setOf("MEANING")),
            adjectiveConfig = TopicAdjectiveConfig(modes = setOf("TYPED")),
            otherSubtypeModes = mapOf(
                "Adverb" to setOf("MEANING"),
                "Preposition" to setOf("TYPED")
            ),
            isShuffle = false
        )

        assertEquals(10, queue.size)
        assertEquals(3, queue.count { it.wordType == "Noun" && it.mode == "ARTICLE" })
        assertEquals(3, queue.count { it.wordType == "Noun" && it.mode == "TYPED" })
        assertEquals(1, queue.count { it.wordType == "Verb" && it.mode == "MEANING" })
        assertEquals(1, queue.count { it.wordType == "Adjective" && it.mode == "TYPED" })
        assertEquals(1, queue.count { it.wordType == "Adverb" && it.mode == "MEANING" })
        assertEquals(1, queue.count { it.wordType == "Preposition" && it.mode == "TYPED" })
        assertEquals(0, queue.count { it.wordType == "Conjunction" })
    }

    @Test
    fun test4_mixImportAndTopicPracticeUI_endToEndComposeJourneyAndDynamicSync() {
        val (_, vm) = createViewModel()

        composeTestRule.setContent {
            val currentScreen by vm.currentScreen.collectAsState()
            MyApplicationTheme(darkTheme = false) {
                when (currentScreen) {
                    "practice" -> PracticeSelectionScreen(viewModel = vm)
                    "topic_practice" -> TopicPracticeScreen(viewModel = vm)
                    else -> AddVocabularyScreen(viewModel = vm)
                }
            }
        }
        composeTestRule.waitForIdle()

        // Existing tabs preserved
        composeTestRule.onNodeWithTag("import_tab_manual").assertIsDisplayed()
        composeTestRule.onNodeWithTag("import_tab_batch").assertIsDisplayed()

        // Switch to Mix tab
        composeTestRule.onNodeWithTag("import_tab_mix").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("mix_load_sample_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("mix_validate_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasTestTag("mix_preview_summary_card"))
        composeTestRule.onNodeWithTag("mix_preview_summary_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Thema 01: Alltag & Einkaufen").assertIsDisplayed()

        composeTestRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasTestTag("mix_save_btn"))
        composeTestRule.onNodeWithTag("mix_save_btn").performClick()

        awaitCondition {
            vm.allThemas.value.size == 1 && vm.allVocabulary.value.size == 10
        }

        // Navigate to PracticeSelectionScreen and verify "Topic Practice" entry card appears
        vm.setScreen("practice")
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasTestTag("topic_practice_selector_card"))
        composeTestRule.onNodeWithTag("topic_practice_selector_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("1 active Thema ready").assertIsDisplayed()

        // Open Topic Practice
        composeTestRule.onNodeWithTag("topic_practice_selector_card").performClick()
        composeTestRule.waitForIdle()

        // A1 shows Thema 01, A2 shows empty message
        composeTestRule.onNodeWithTag("topic_thema_card_A1_01").assertIsDisplayed()
        composeTestRule.onNodeWithTag("topic_level_chip_A2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("No Themen found for Level A2 yet.").assertIsDisplayed()

        // Back to A1 -> verify dynamic word-type option cards appear for present types
        composeTestRule.onNodeWithTag("topic_level_chip_A1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("topic_type_card_noun").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("topic_type_card_verb").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("topic_type_card_adjective").performScrollTo().assertIsDisplayed()

        // Launch combined Topic Practice session
        composeTestRule.onNodeWithTag("topic_start_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // First card reuses Noun ArticlePracticeCard ("der Korb")
        composeTestRule.onNodeWithTag("article_practice_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("article_btn_der").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_article_next").performClick()
        composeTestRule.waitForIdle()

        // Card #2 is "das Wasser" -> verify it is shown, then dynamically soft-delete it and ensure session advances cleanly to "der Zucker"
        composeTestRule.onNodeWithText("Wasser", substring = true).assertIsDisplayed()
        val wasser = vm.allVocabulary.value.first { it.word == "das Wasser" }
        vm.deleteVocabularyWord(wasser)
        awaitCondition {
            vm.allVocabulary.value.none { it.id == wasser.id }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("article_practice_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Zucker", substring = true).assertIsDisplayed()
    }

    @Test
    fun test5_roomMigration13To14_andLegacyAndNewBackupCompatibility() {
        val dbName = "migration_13_14_${System.nanoTime()}.db"
        tempDbFiles.add(dbName)
        val dbFile = application.getDatabasePath(dbName)

        // Step A: Let Room create all tables cleanly at v14, then downgrade SQLite file to exact v13 schema
        // (no `themas` table, no `pluralPattern`/`themaId`/`themaName`/`themaNumber` columns on `vocabulary`)
        val bootstrapDb = Room.databaseBuilder(application, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        bootstrapDb.openHelper.writableDatabase
        bootstrapDb.close()

        val rawSqlite = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READWRITE)
        rawSqlite.execSQL("DROP TABLE IF EXISTS `vocab_thema_links`")
        rawSqlite.execSQL("DROP TABLE IF EXISTS `themas`")
        rawSqlite.execSQL("DROP TABLE IF EXISTS `vocabulary`")
        rawSqlite.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `vocabulary` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `word` TEXT NOT NULL,
                `englishMeaning` TEXT NOT NULL,
                `banglaMeaning` TEXT NOT NULL,
                `partOfSpeech` TEXT NOT NULL,
                `cefrLevel` TEXT NOT NULL,
                `exampleSentence` TEXT NOT NULL,
                `exampleTranslation` TEXT NOT NULL,
                `exampleTranslationBangla` TEXT NOT NULL,
                `isLearned` INTEGER NOT NULL,
                `lastLearnedTimestamp` INTEGER NOT NULL,
                `nextReviewTimestamp` INTEGER NOT NULL,
                `difficultyRating` TEXT NOT NULL,
                `levelCode` INTEGER NOT NULL,
                `article` TEXT NOT NULL,
                `pluralForm` TEXT NOT NULL,
                `perfektForm` TEXT NOT NULL,
                `topic` TEXT NOT NULL,
                `isConfused` INTEGER NOT NULL,
                `easyStreak` INTEGER NOT NULL,
                `isArchived` INTEGER NOT NULL,
                `praeteritumForm` TEXT NOT NULL,
                `comparativeForm` TEXT NOT NULL,
                `superlativeForm` TEXT NOT NULL,
                `grammarForm` TEXT NOT NULL,
                `isImported` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL,
                `validationError` TEXT NOT NULL,
                `learnedSequence` INTEGER NOT NULL,
                `memoryStrength` REAL,
                `srsState` TEXT,
                `nextReview` INTEGER,
                `reviewHistory` TEXT,
                `lastReviewedAt` INTEGER,
                `intervalDays` INTEGER
            )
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
                `grammarForm`, `isImported`, `isDeleted`, `validationError`, `learnedSequence`
            ) VALUES (
                'lernen', 'to learn', 'শেখা', 'Verb', 'A1',
                'Ich lerne Deutsch.', 'I learn German.', '',
                1, 1000, 0, 'easy', 1, '', '', 'hat gelernt', 'Education', 0,
                1, 1, 'lernte', '', '', '', 1, 0, '', 1
            )
            """.trimIndent()
        )
        rawSqlite.version = 13
        rawSqlite.close()

        // Step B: Reopen DB at v15 using authentic MIGRATION_13_14 + MIGRATION_14_15 (no destructive migration fallback)
        val db14 = Room.databaseBuilder(application, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_13_14, AppDatabase.MIGRATION_14_15)
            .allowMainThreadQueries()
            .build()
        database = db14
        AppDatabase.overrideInstanceForTesting(db14)

        val vm = registerVm(GermanLingoViewModel(application))
        awaitCondition { vm.allVocabulary.value.any { it.word == "lernen" } }

        // Pre-existing v13 word survived intact with safe default Thema fields
        val migratedWord = vm.allVocabulary.value.first { it.word == "lernen" }
        assertTrue(migratedWord.isArchived)
        assertEquals("", migratedWord.themaId)
        assertEquals(0, migratedWord.themaNumber)

        // Save new Mix Import Thema into migrated DB and export backup JSON
        val mixWords = MixImportParser.parseAndValidate(
            rawText = "WORD: der Bahnsteig | PLURAL: die Bahnsteige | EN: platform | BN: প্ল্যাটফর্ম | TYPE: Noun",
            selectedLevel = "B1",
            enteredThemaName = "Bahnhof",
            existingVocab = vm.allVocabulary.value
        ).validRecords
        vm.saveMixImportBatch("B1", "Bahnhof", mixWords)
        awaitCondition { vm.allThemas.value.size == 1 && vm.allVocabulary.value.any { it.word == "der Bahnsteig" } }

        val exportedJson = runBlocking { vm.performAllDataExport() }
        assertTrue(exportedJson.contains("Bahnhof"))
        assertTrue(exportedJson.contains("themas"))

        // Close first VM and DB before opening fresh instance (simulating reinstall / new device)
        viewModelStore.clear()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(50)
        AppDatabase.overrideInstanceForTesting(null)
        db14.close()

        val (_, freshVm) = createViewModel()
        val restoreResult = runBlocking { freshVm.performAllDataRestore(exportedJson) }
        assertTrue(restoreResult.isSuccess)
        awaitCondition { freshVm.allThemas.value.size == 1 && freshVm.allVocabulary.value.any { it.word == "der Bahnsteig" } }
        assertEquals("Bahnhof", freshVm.allThemas.value.first().themaName)

        // Verify legacy backup JSON without "themas" or new vocabulary fields restores cleanly too
        val legacyJson = """
            {
              "version": 1,
              "timestamp": 1700000000000,
              "vocabularies": [
                {
                  "id": 50,
                  "word": "das Buch",
                  "englishMeaning": "book",
                  "banglaMeaning": "বই",
                  "partOfSpeech": "Noun",
                  "cefrLevel": "A1",
                  "exampleSentence": "Das Buch ist gut.",
                  "exampleTranslation": "The book is good.",
                  "article": "das"
                }
              ],
              "userStats": {
                "id": 1,
                "xp": 100,
                "streak": 2,
                "longestStreak": 2,
                "lastActiveDate": "2026-01-01",
                "dailyGoal": 10,
                "wordsLearnedToday": 1
              },
              "connectors": [],
              "prepositions": [],
              "sentencePatterns": [],
              "dailyActivities": []
            }
        """.trimIndent()
        val legacyRestore = runBlocking { freshVm.performAllDataRestore(legacyJson) }
        assertTrue(legacyRestore.isSuccess)
        awaitCondition { freshVm.allVocabulary.value.any { it.word == "das Buch" } }
        val restoredLegacy = freshVm.allVocabulary.value.first { it.word == "das Buch" }
        assertEquals("", restoredLegacy.themaId)
        assertNotNull(restoredLegacy.pluralPattern)
    }

    @Test
    fun test6_existingRegression_learnedSerialNumberingPreservedWithMixImportWords() {
        val sampleText = MixImportParser.getSampleMixTemplate()
        val parsed = MixImportParser.parseAndValidate(sampleText, "A1", "", emptyList()).validRecords
        val archived = parsed.mapIndexed { idx, v ->
            v.copy(id = idx + 1, isLearned = true, isArchived = true, learnedSequence = (idx + 1).toLong())
        }

        val nounSets = buildArchivedCategorySets(archived, "A1", "Noun")
        assertEquals(1, nounSets.size)
        assertEquals(3, nounSets[0].size)
        assertEquals("01", formatSerialNumber(1))

        val otherSets = buildArchivedCategorySets(archived, "A1", "Others")
        assertEquals(1, otherSets.size)
        assertEquals(5, otherSets[0].size)
    }
}
