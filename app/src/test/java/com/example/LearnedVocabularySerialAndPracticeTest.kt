package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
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
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.database.VocabularyEntity
import com.example.data.database.buildArchivedCategorySets
import com.example.data.database.formatSerialNumber
import com.example.data.database.resolveCustomPracticeRange
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.ui.theme.MyApplicationTheme
import com.example.view.DoneArchiveScreen
import com.example.view.OthersPracticeScreen
import com.example.view.PracticeScreen
import com.example.view.PracticeSelectionScreen
import com.example.view.VerbPracticeScreen
import com.example.viewmodel.GermanLingoViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
@Config(sdk = [36])
class LearnedVocabularySerialAndPracticeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var application: Application
    private var database: AppDatabase? = null
    private val tempDbFiles = mutableListOf<String>()

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        clearSharedPrefs()
    }

    @After
    fun tearDown() {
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

    private fun makeArchivedWord(
        id: Int,
        word: String,
        english: String = "eng_$word",
        bangla: String = "ban_$word",
        pos: String = "Verb",
        level: String = "A1",
        article: String = "",
        seq: Long = id.toLong()
    ): VocabularyEntity {
        return VocabularyEntity(
            id = id,
            word = word,
            englishMeaning = english,
            banglaMeaning = bangla,
            partOfSpeech = pos,
            cefrLevel = level,
            exampleSentence = "Das ist $word.",
            exampleTranslation = "This is $english.",
            exampleTranslationBangla = bangla,
            isLearned = true,
            isArchived = true,
            isDeleted = false,
            article = article,
            learnedSequence = seq
        )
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

    private fun createViewModelWithWords(words: List<VocabularyEntity>): Pair<AppDatabase, GermanLingoViewModel> {
        val db = createInMemoryDb()
        runBlocking {
            db.vocabularyDao().insertVocabulary(words)
        }
        val viewModel = GermanLingoViewModel(application)
        awaitCondition {
            viewModel.allVocabulary.value.size >= words.size
        }
        return db to viewModel
    }

    @Test
    fun test1_normalNumbering_hundredWordSetDisplays01To100() {
        val words = (1..100).map { i ->
            makeArchivedWord(
                id = i,
                word = "verb_${i.toString().padStart(3, '0')}",
                pos = "Verb",
                level = "A1",
                seq = i.toLong()
            )
        }
        val (_, viewModel) = createViewModelWithWords(words)

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                DoneArchiveScreen(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("archive_folder_level_A1").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("100 / 100 words").assertIsDisplayed()
        composeTestRule.onNodeWithTag("set_card_A1_Verb_1").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("100 of 100 words shown").assertIsDisplayed()
        composeTestRule.onNodeWithTag("set_word_serial_1").assertTextEquals("01")
        composeTestRule.onNodeWithTag("set_word_serial_2").assertTextEquals("02")

        composeTestRule.onNode(hasTestTag("set_word_card_verb_001"))
            .assertIsDisplayed()

        // Verify the underlying set builds 100 items and formats serial 100 cleanly
        val sets = buildArchivedCategorySets(viewModel.allVocabulary.value, "A1", "Verb")
        assertEquals(1, sets.size)
        assertEquals(100, sets[0].size)
        assertEquals("01", formatSerialNumber(1))
        assertEquals("100", formatSerialNumber(100))

        // Scroll LazyColumn to the 100th item and assert its rendered serial is "100"
        composeTestRule.onNode(androidx.compose.ui.test.hasScrollAction())
            .performScrollToNode(hasTestTag("set_word_card_verb_100"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("set_word_serial_100").assertTextEquals("100")
    }

    @Test
    fun test2_deleteMiddleWord_renumbersContinuouslyAndUpdatesCount() {
        val names = listOf("machen", "gehen", "lernen", "kommen", "spielen", "schreiben")
        val words = names.mapIndexed { idx, name ->
            makeArchivedWord(id = idx + 1, word = name, pos = "Verb", level = "A1", seq = (idx + 1).toLong())
        }
        val (_, viewModel) = createViewModelWithWords(words)

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                DoneArchiveScreen(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("archive_folder_level_A1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("set_card_A1_Verb_1").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("6 of 6 words shown").assertIsDisplayed()
        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("set_word_serial_3"))
        composeTestRule.onNodeWithTag("set_word_serial_3").assertTextEquals("03")
        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("set_word_serial_4"))
        composeTestRule.onNodeWithTag("set_word_serial_4").assertTextEquals("04")

        // Delete word at serial 03 ("lernen")
        viewModel.deleteVocabularyWord(words[2])
        awaitCondition {
            viewModel.allVocabulary.value.none { it.id == 3 }
        }
        composeTestRule.waitForIdle()

        // Old 04 ("kommen", id=4) is now 03, count reduced to 5
        composeTestRule.onNodeWithText("5 of 5 words shown").assertIsDisplayed()
        composeTestRule.onNodeWithTag("set_word_card_lernen").assertDoesNotExist()
        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("set_word_serial_1"))
        composeTestRule.onNodeWithTag("set_word_serial_1").assertTextEquals("01")
        composeTestRule.onNodeWithTag("set_word_serial_2").assertTextEquals("02")
        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("set_word_serial_4"))
        composeTestRule.onNodeWithTag("set_word_serial_4").assertTextEquals("03")
        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("set_word_serial_5"))
        composeTestRule.onNodeWithTag("set_word_serial_5").assertTextEquals("04")
        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("set_word_serial_6"))
        composeTestRule.onNodeWithTag("set_word_serial_6").assertTextEquals("05")
    }

    @Test
    fun test3_practiceAfterDeletion_returnsExactCurrentRangeInMeaningAndTypedRecall() {
        val names = listOf("machen", "gehen", "lernen", "kommen", "spielen", "schreiben")
        val words = names.mapIndexed { idx, name ->
            makeArchivedWord(id = idx + 1, word = name, pos = "Verb", level = "A1", seq = (idx + 1).toLong())
        }
        val (_, viewModel) = createViewModelWithWords(words)

        // Delete word at serial 03 ("lernen")
        viewModel.deleteVocabularyWord(words[2])
        awaitCondition {
            viewModel.allVocabulary.value.none { it.id == 3 }
        }

        // Select Set 1 range 03-05 -> must be current 03, 04, 05 = kommen, spielen, schreiben
        viewModel.setupCustomPracticeFilter(
            level = "A1",
            category = "Verb",
            setNumber = 1,
            rangeText = "03-05"
        )
        val filtered = viewModel.customFilteredWords ?: emptyList()
        assertEquals(listOf("kommen", "spielen", "schreiben"), filtered.map { it.word })

        // Verify Meaning Recall & Typed Recall in VerbPracticeScreen start with exact 3 cards in serial order
        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                VerbPracticeScreen(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("3 customized practice words ready").assertIsDisplayed()

        // Start Meaning Recall
        composeTestRule.onNodeWithTag("verb_mode_card_meaning").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Verb Card 1 of 3").assertIsDisplayed()
        composeTestRule.onNodeWithText("ban_kommen", substring = true).assertIsDisplayed()

        // Go back to mode selection and launch Typed Recall
        composeTestRule.onNodeWithTag("verb_practice_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("verb_mode_card_typed").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Verb Card 1 of 3").assertIsDisplayed()
        composeTestRule.onNodeWithText("ban_kommen", substring = true).assertIsDisplayed()
    }

    @Test
    fun test4_setIsolation_andRange20To40NeverMixesSetsOrTruncates() {
        val a1Set1 = (1..100).map { i ->
            makeArchivedWord(
                id = i,
                word = "S1Noun$i",
                pos = "Noun",
                level = "A1",
                article = "der",
                seq = i.toLong()
            )
        }
        val a1Set2 = (1..50).map { i ->
            makeArchivedWord(
                id = 100 + i,
                word = "S2Noun$i",
                pos = "Noun",
                level = "A1",
                article = "die",
                seq = (100 + i).toLong()
            )
        }
        val a2Set1 = (1..15).map { i ->
            makeArchivedWord(
                id = 200 + i,
                word = "A2Noun$i",
                pos = "Noun",
                level = "A2",
                article = "das",
                seq = (200 + i).toLong()
            )
        }
        val (_, viewModel) = createViewModelWithWords(a1Set1 + a1Set2 + a2Set1)

        // Selecting Set 2 range 03-05 must only include Set 2 nouns 3..5, zero from Set 1 or A2
        viewModel.setupCustomPracticeFilter(
            level = "A1",
            category = "Noun",
            setNumber = 2,
            rangeText = "03-05"
        )
        val set2Slice = viewModel.customFilteredWords ?: emptyList()
        assertEquals(listOf("S2Noun3", "S2Noun4", "S2Noun5"), set2Slice.map { it.word })
        assertTrue(set2Slice.none { it.word.startsWith("S1") || it.word.startsWith("A2") })

        // Selecting Set 2 range 20-40 returns exact 21 words numbered 20..40 in Set 2
        viewModel.setupCustomPracticeFilter(
            level = "A1",
            category = "Noun",
            setNumber = 2,
            rangeText = "20-40"
        )
        val range20To40 = viewModel.customFilteredWords ?: emptyList()
        assertEquals(21, range20To40.size)
        assertEquals("S2Noun20", range20To40.first().word)
        assertEquals("S2Noun40", range20To40.last().word)

        // Selecting Set 1 range 01-50 in PracticeScreen must NOT truncate to 30
        viewModel.setupCustomPracticeFilter(
            level = "A1",
            category = "Noun",
            setNumber = 1,
            rangeText = "1-50"
        )
        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                PracticeScreen(viewModel = viewModel, type = "Noun")
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mode_card_meaning").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Card 1 of 50").assertIsDisplayed()

        // Invalid set number must return emptyList rather than falling back to Set 1
        assertEquals(
            emptyList<VocabularyEntity>(),
            resolveCustomPracticeRange(viewModel.allVocabulary.value, "A1", "Noun", 5, "1-5")
        )
    }

    @Test
    fun test5_multipleDeletions_maintainContinuousNumberingAndAccuratePracticeRange() {
        val words = (1..12).map { i ->
            makeArchivedWord(
                id = i,
                word = "adj_$i",
                pos = "Adjective",
                level = "B1",
                seq = i.toLong()
            )
        }
        val (_, viewModel) = createViewModelWithWords(words)

        // Delete first (1), middle (5), and later (10)
        viewModel.deleteVocabularyWord(words[0])
        viewModel.deleteVocabularyWordsInBatch(listOf(words[4], words[9]))
        awaitCondition {
            viewModel.allVocabulary.value.size == 9
        }

        val sets = buildArchivedCategorySets(viewModel.allVocabulary.value, "B1", "Adjective")
        assertEquals(1, sets.size)
        assertEquals(
            listOf("adj_2", "adj_3", "adj_4", "adj_6", "adj_7", "adj_8", "adj_9", "adj_11", "adj_12"),
            sets[0].map { it.word }
        )

        // Practice range 03-06 -> exact current 03..06 = adj_4, adj_6, adj_7, adj_8
        viewModel.setupCustomPracticeFilter("B1", "Adjective", 1, "03-06")
        assertEquals(
            listOf("adj_4", "adj_6", "adj_7", "adj_8"),
            viewModel.customFilteredWords?.map { it.word }
        )
    }

    @Test
    fun test6_persistence_reopeningDatabasePreservesOrderSerialsAndPracticeRange() {
        val dbName = "test_persistence_${System.nanoTime()}.db"
        tempDbFiles.add(dbName)

        val initialWords = (1..10).map { i ->
            makeArchivedWord(
                id = i,
                word = "persist_v_$i",
                pos = "Verb",
                level = "A1",
                seq = i.toLong()
            )
        }

        // Session 1: populate, delete serial 03, then close DB
        val db1 = Room.databaseBuilder(application, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            db1.vocabularyDao().insertVocabulary(initialWords)
        }
        AppDatabase.overrideInstanceForTesting(db1)
        val vm1 = GermanLingoViewModel(application)
        awaitCondition { vm1.allVocabulary.value.size == 10 }

        vm1.deleteVocabularyWord(initialWords[2])
        awaitCondition { vm1.allVocabulary.value.size == 9 }

        AppDatabase.overrideInstanceForTesting(null)
        db1.close()

        // Session 2: reopen database and create fresh ViewModel
        val db2 = Room.databaseBuilder(application, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        database = db2
        AppDatabase.overrideInstanceForTesting(db2)

        val vm2 = GermanLingoViewModel(application)
        awaitCondition { vm2.allVocabulary.value.count { it.isArchived } == 9 }

        vm2.setupCustomPracticeFilter("A1", "Verb", 1, "03-05")
        assertEquals(
            listOf("persist_v_4", "persist_v_5", "persist_v_6"),
            vm2.customFilteredWords?.map { it.word }
        )

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                DoneArchiveScreen(viewModel = vm2)
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("archive_folder_level_A1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("set_card_A1_Verb_1").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("9 of 9 words shown").assertIsDisplayed()
        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("set_word_serial_4"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("set_word_serial_4").assertTextEquals("03")
        composeTestRule.onNodeWithTag("set_word_card_persist_v_3").assertDoesNotExist()
    }

    @Test
    fun test7_existingFunctionality_standardPracticeLevelFilteringAndRestoreStillWork() {
        val othersA1 = (1..3).map { i ->
            makeArchivedWord(id = i, word = "other_a1_$i", pos = "Adverb", level = "A1", seq = i.toLong())
        }
        val othersA2 = (4..5).map { i ->
            makeArchivedWord(id = i, word = "other_a2_$i", pos = "Adverb", level = "A2", seq = i.toLong())
        }
        val nouns = (6..8).map { i ->
            makeArchivedWord(id = i, word = "der Tisch$i", pos = "Noun", level = "A1", article = "der", seq = i.toLong())
        }
        val (_, viewModel) = createViewModelWithWords(othersA1 + othersA2 + nouns)

        // Set a custom filter first, then verify PracticeSelectionScreen standard card clears it
        viewModel.setupCustomPracticeFilter("A1", "Noun", 1, "01-02")
        assertTrue(viewModel.isCustomFilteringActive)

        composeTestRule.setContent {
            val currentScreen by viewModel.currentScreen.collectAsState()
            MyApplicationTheme(darkTheme = false) {
                when (currentScreen) {
                    "practice_others" -> OthersPracticeScreen(viewModel = viewModel)
                    else -> PracticeSelectionScreen(viewModel = viewModel)
                }
            }
        }
        // Reset screen back to PracticeSelectionScreen for click test
        viewModel.setScreen("practice")
        composeTestRule.waitForIdle()

        composeTestRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasTestTag("practice_others_selector_card"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("practice_others_selector_card").performClick()
        composeTestRule.waitForIdle()
        assertFalse(viewModel.isCustomFilteringActive)

        // Verify restoreWord removes word from archived and shifts remaining serials
        viewModel.restoreWord(othersA1[0])
        awaitCondition {
            viewModel.allVocabulary.value.first { it.id == 1 }.let { !it.isArchived }
        }
        val remainingA1Others = buildArchivedCategorySets(viewModel.allVocabulary.value, "A1", "Others")
        assertEquals(listOf("other_a1_2", "other_a1_3"), remainingA1Others[0].map { it.word })

        // Verify standard Others Practice Mode (Meaning Recall & Typed Recall) still launches cleanly
        composeTestRule.onNodeWithTag("start_others_meaning_practice_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Vessel card 1 of 4").assertIsDisplayed()
    }
}
