package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.database.ThemaEntity
import com.example.data.database.VocabThemaLinkEntity
import com.example.data.database.VocabularyEntity
import com.example.ui.theme.MyApplicationTheme
import com.example.view.AdjectivePracticeScreen
import com.example.view.OthersPracticeScreen
import com.example.view.PracticeScreen
import com.example.view.PracticeSelectionScreen
import com.example.view.SmartFolderEngine
import com.example.view.TopicPracticeScreen
import com.example.view.VerbPracticeScreen
import com.example.viewmodel.GermanLingoViewModel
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class ModernPracticeFolderFlowTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var application: Application
    private var database: AppDatabase? = null
    private val viewModelStore = ViewModelStore()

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
        initialVocab: List<VocabularyEntity>,
        initialThemas: List<ThemaEntity> = emptyList(),
        initialLinks: List<VocabThemaLinkEntity> = emptyList()
    ): Pair<AppDatabase, GermanLingoViewModel> {
        val db = createInMemoryDb()
        runBlocking {
            db.vocabularyDao().insertVocabulary(initialVocab)
            if (initialThemas.isNotEmpty()) db.themaDao().insertThemas(initialThemas)
            if (initialLinks.isNotEmpty()) db.vocabThemaLinkDao().insertLinks(initialLinks)
        }
        val vm = registerVm(GermanLingoViewModel(application))
        awaitCondition {
            vm.allVocabulary.value.size >= initialVocab.count { !it.isDeleted } &&
                vm.allThemas.value.size >= initialThemas.count { !it.isDeleted }
        }
        return db to vm
    }

    private fun archivedWord(
        id: Int,
        word: String,
        pos: String = "Noun",
        level: String = "A2",
        article: String = if (pos == "Noun") "der" else "",
        seq: Long = id.toLong(),
        isDeleted: Boolean = false
    ) = VocabularyEntity(
        id = id,
        word = word,
        englishMeaning = "eng_$word",
        banglaMeaning = "ban_$word",
        partOfSpeech = pos,
        cefrLevel = level,
        exampleSentence = "Beispiel $word.",
        exampleTranslation = "Example $word.",
        exampleTranslationBangla = "ban_$word",
        isLearned = true,
        isArchived = true,
        isDeleted = isDeleted,
        article = article,
        learnedSequence = seq
    )

    // Reqs 1-8: Practice -> Smart Custom Practice -> A2 -> Noun Set 2 -> 20-40 (21 words) -> Start Practice
    @Test
    fun test01_endToEndFolderFlow_a2NounSet2Range20To40_startsExact21WordsWithoutCrossPollution() {
        val words = mutableListOf<VocabularyEntity>()
        // A1 Nouns (Set 1: 30 words)
        for (i in 1..30) {
            words.add(archivedWord(id = i, word = "A1Noun_$i", pos = "Noun", level = "A1", seq = i.toLong()))
        }
        // A2 Nouns Set 1 (1..100) + Set 2 (101..200)
        for (i in 1..200) {
            words.add(archivedWord(id = 1000 + i, word = "A2Noun_$i", pos = "Noun", level = "A2", seq = i.toLong()))
        }
        // A2 Verbs Set 1 (10 words)
        for (i in 1..10) {
            words.add(archivedWord(id = 2000 + i, word = "A2Verb_$i", pos = "Verb", level = "A2", seq = i.toLong()))
        }

        val (_, vm) = createViewModel(words)

        composeTestRule.setContent {
            val currentScreen by vm.currentScreen.collectAsState()
            MyApplicationTheme(darkTheme = true) {
                when (currentScreen) {
                    "practice_nouns" -> PracticeScreen(viewModel = vm, type = "Noun")
                    "practice_verbs" -> VerbPracticeScreen(viewModel = vm)
                    else -> PracticeSelectionScreen(viewModel = vm)
                }
            }
        }
        vm.setScreen("practice")
        composeTestRule.waitForIdle()

        // 1 & 2. Open Smart Custom Practice
        composeTestRule.onNodeWithTag("smart_custom_practice_entry_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_custom_browse_btn").performClick()
        composeTestRule.waitForIdle()

        // Only A1 and A2 appear (B1, B2, C1 have 0 archived words so hidden)
        composeTestRule.onNodeWithTag("smart_folder_level_A1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_folder_level_A2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_folder_level_B1").assertDoesNotExist()
        composeTestRule.onNodeWithText("Learned Vocabulary").assertIsDisplayed()

        // 3. Select A2
        composeTestRule.onNodeWithTag("smart_folder_level_A2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Learned Vocabulary / A2").assertIsDisplayed()

        // 4. Open Noun Set 2
        composeTestRule.onNodeWithTag("smart_folder_set_list")
            .performScrollToNode(hasTestTag("smart_folder_set_Noun_2"))
        composeTestRule.onNodeWithTag("smart_folder_set_Noun_2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Learned Vocabulary / A2 / Noun Set 2").assertIsDisplayed()

        // 5. Select range 20-40 -> verify exactly 21 words selected
        composeTestRule.onNodeWithTag("smart_range_chip_20-40").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("A2 / Noun Set 2").assertIsDisplayed()
        composeTestRule.onNodeWithText("Words 20–40").assertIsDisplayed()
        composeTestRule.onNodeWithText("21 words selected").assertIsDisplayed()

        // 6 & 7 & 8. Start Practice -> exact 21 words (A2Noun_120..A2Noun_140), none from Set 1 / A1 / Verb
        composeTestRule.onNodeWithTag("smart_folder_start_practice_btn").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        val activeSlice = vm.customFilteredWords ?: emptyList()
        assertEquals(21, activeSlice.size)
        assertEquals("A2Noun_120", activeSlice.first().word)
        assertEquals("A2Noun_140", activeSlice.last().word)
        assertTrue(activeSlice.all { it.cefrLevel == "A2" && it.partOfSpeech == "Noun" && it.id in 1120..1140 })

        composeTestRule.onNodeWithText("21 customized practice words ready").assertIsDisplayed()

        // Existing Noun practice modes (Article, Meaning Recall, Typed Recall) remain preserved
        composeTestRule.onNodeWithTag("mode_card_meaning").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Card 1 of 21").assertIsDisplayed()
        composeTestRule.onNodeWithText("ban_A2Noun_120", substring = true).assertIsDisplayed()
    }

    // Req 9: Deleting a vocabulary item recalculates numbering and updates practice range slice accurately
    @Test
    fun test02_deletionInSet_updatesSerialOrderAndRangeSliceAccurately() {
        val verbs = (1..30).map { i ->
            archivedWord(id = i, word = "verb_$i", pos = "Verb", level = "A2", seq = i.toLong())
        }
        val (_, vm) = createViewModel(verbs)

        composeTestRule.setContent {
            val currentScreen by vm.currentScreen.collectAsState()
            MyApplicationTheme(darkTheme = true) {
                when (currentScreen) {
                    "practice_verbs" -> VerbPracticeScreen(viewModel = vm)
                    else -> PracticeSelectionScreen(viewModel = vm)
                }
            }
        }
        vm.setScreen("practice")
        composeTestRule.waitForIdle()

        // Delete #2 and #22
        vm.deleteVocabularyWordsInBatch(listOf(verbs[1], verbs[21]))
        awaitCondition { vm.allVocabulary.value.size == 28 }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("smart_custom_browse_btn").performClick()
        composeTestRule.onNodeWithTag("smart_folder_level_A2").performClick()
        composeTestRule.onNodeWithTag("smart_folder_set_Verb_1").performClick()
        composeTestRule.waitForIdle()

        // Set now shows 28 words; select Custom Range From=2 To=22 -> 21 active words excluding deleted #2 and #22
        composeTestRule.onNodeWithText("Available words: 28 • Category: Verb").assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_range_from_input").performTextReplacement("2")
        composeTestRule.onNodeWithTag("smart_range_to_input").performTextReplacement("22")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("21 words selected").assertIsDisplayed()

        composeTestRule.onNodeWithTag("smart_folder_start_practice_btn").performClick()
        composeTestRule.waitForIdle()

        val filtered = vm.customFilteredWords ?: emptyList()
        assertEquals(21, filtered.size)
        assertFalse(filtered.any { it.word == "verb_2" || it.word == "verb_22" })
        assertEquals("verb_3", filtered.first().word) // former #3 shifted to #2
        assertEquals("verb_24", filtered.last().word) // #24 shifted to #22 after 2 deletions
        composeTestRule.onNodeWithText("21 customized practice words ready").assertIsDisplayed()
    }

    // Req 10 & 11: ALL, custom ranges, validation bounds, and Set < 20 words
    @Test
    fun test03_smallSetUnder20Words_hidesOversizedPresets_validatesBoundsAndAllWorks() {
        val adjs = (1..12).map { i ->
            archivedWord(id = i, word = "adj_$i", pos = "Adjective", level = "B1", seq = i.toLong())
        }
        val (_, vm) = createViewModel(adjs)

        composeTestRule.setContent {
            val currentScreen by vm.currentScreen.collectAsState()
            MyApplicationTheme(darkTheme = true) {
                when (currentScreen) {
                    "practice_adjectives" -> AdjectivePracticeScreen(viewModel = vm)
                    else -> PracticeSelectionScreen(viewModel = vm)
                }
            }
        }
        vm.setScreen("practice")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("smart_custom_browse_btn").performClick()
        composeTestRule.onNodeWithTag("smart_folder_level_B1").performClick()
        composeTestRule.onNodeWithTag("smart_folder_set_Adjective_1").performClick()
        composeTestRule.waitForIdle()

        // ALL is valid (12 words), while 1-20 and 20-40 must not appear because set size is 12
        composeTestRule.onNodeWithTag("smart_range_chip_ALL").assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_range_chip_1-20").assertDoesNotExist()
        composeTestRule.onNodeWithTag("smart_range_chip_20-40").assertDoesNotExist()
        composeTestRule.onNodeWithText("12 words selected").assertIsDisplayed()

        // Invalid range checks:
        // 1) Start < 1
        composeTestRule.onNodeWithTag("smart_range_from_input").performTextReplacement("0")
        composeTestRule.onNodeWithTag("smart_folder_start_practice_btn").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("smart_range_error_text").assertIsDisplayed()

        // 2) End > 12
        composeTestRule.onNodeWithTag("smart_range_from_input").performTextReplacement("1")
        composeTestRule.onNodeWithTag("smart_range_to_input").performTextReplacement("15")
        composeTestRule.onNodeWithTag("smart_folder_start_practice_btn").assertIsNotEnabled()

        // 3) Start > End
        composeTestRule.onNodeWithTag("smart_range_from_input").performTextReplacement("9")
        composeTestRule.onNodeWithTag("smart_range_to_input").performTextReplacement("4")
        composeTestRule.onNodeWithTag("smart_folder_start_practice_btn").assertIsNotEnabled()

        // 4) Valid custom range 3-7 -> 5 words
        composeTestRule.onNodeWithTag("smart_range_from_input").performTextReplacement("3")
        composeTestRule.onNodeWithTag("smart_range_to_input").performTextReplacement("7")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("5 words selected").assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_folder_start_practice_btn").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf("adj_3", "adj_4", "adj_5", "adj_6", "adj_7"), vm.customFilteredWords?.map { it.word })
        composeTestRule.onNodeWithText("5 customized practice words ready").assertIsDisplayed()
    }

    // Req 12 & Navigation: Mixed Others category, Back navigation resets, and Level/Set reset rules
    @Test
    fun test04_allCategoriesNavigationBackAndResetRules() {
        val mixedOthers = listOf(
            archivedWord(1, "trotzdem", pos = "Adverb", level = "B2", seq = 1),
            archivedWord(2, "wegen", pos = "Preposition", level = "B2", seq = 2),
            archivedWord(3, "obwohl", pos = "Conjunction", level = "B2", seq = 3)
        )
        val a1Nouns = listOf(
            archivedWord(4, "der Baum", pos = "Noun", level = "A1", seq = 4),
            archivedWord(5, "das Haus", pos = "Noun", level = "A1", seq = 5)
        )
        val (_, vm) = createViewModel(mixedOthers + a1Nouns)

        composeTestRule.setContent {
            val currentScreen by vm.currentScreen.collectAsState()
            MyApplicationTheme(darkTheme = true) {
                when (currentScreen) {
                    "practice_others" -> OthersPracticeScreen(viewModel = vm)
                    else -> PracticeSelectionScreen(viewModel = vm)
                }
            }
        }
        vm.setScreen("practice")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("smart_custom_browse_btn").performClick()

        // Open A1 -> Noun Set 1 -> back -> back to Level -> open B2 -> verify previous selection reset
        composeTestRule.onNodeWithTag("smart_folder_level_A1").performClick()
        composeTestRule.onNodeWithTag("smart_folder_set_Noun_1").performClick()
        composeTestRule.onNodeWithText("Learned Vocabulary / A1 / Noun Set 1").assertIsDisplayed()

        // Back to Set select
        composeTestRule.onNodeWithTag("smart_folder_back_btn").performClick()
        composeTestRule.onNodeWithText("Learned Vocabulary / A1").assertIsDisplayed()

        // Back to Level select
        composeTestRule.onNodeWithTag("smart_folder_back_btn").performClick()
        composeTestRule.onNodeWithText("Learned Vocabulary").assertIsDisplayed()

        // Open B2 -> Others Set 1 -> Launch ALL -> OthersPracticeScreen
        composeTestRule.onNodeWithTag("smart_folder_level_B2").performClick()
        composeTestRule.onNodeWithTag("smart_folder_set_Others_1").performClick()
        composeTestRule.onNodeWithText("3 words selected").assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_folder_start_practice_btn").performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf("trotzdem", "wegen", "obwohl"), vm.customFilteredWords?.map { it.word })
        composeTestRule.onNodeWithText("3 customized practice words ready").assertIsDisplayed()
    }

    // Req 13 & Narrow mobile screen (320dp): Original practice entry points work cleanly without clipping
    @Test
    fun test05_narrowMobileScreenAndPreservedPracticeModes() {
        val thema = ThemaEntity(themaId = "th-1", cefrLevel = "A1", themaNumber = 1, themaName = "Basis")
        val vocab = listOf(
            archivedWord(1, "der Apfel", pos = "Noun", level = "A1", seq = 1),
            archivedWord(2, "gehen", pos = "Verb", level = "A1", seq = 2)
        )
        val links = listOf(VocabThemaLinkEntity(vocabId = 1, themaId = "th-1", cefrLevel = "A1", themaNumber = 1, themaName = "Basis"))
        val (_, vm) = createViewModel(vocab, listOf(thema), links)

        composeTestRule.setContent {
            val currentScreen by vm.currentScreen.collectAsState()
            MyApplicationTheme(darkTheme = true) {
                Box(modifier = Modifier.requiredSize(width = 320.dp, height = 600.dp)) {
                    when (currentScreen) {
                        "topic_practice" -> TopicPracticeScreen(viewModel = vm)
                        "practice_verbs" -> VerbPracticeScreen(viewModel = vm)
                        else -> PracticeSelectionScreen(viewModel = vm)
                    }
                }
            }
        }
        vm.setScreen("practice")
        composeTestRule.waitForIdle()

        // All modernized hub entries render properly inside 320dp narrow screen
        composeTestRule.onNodeWithTag("smart_custom_browse_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("topic_practice_selector_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("1 active Thema ready").assertIsDisplayed()

        composeTestRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasTestTag("practice_verbs_selector_card"))
        composeTestRule.onNodeWithTag("practice_verbs_selector_card").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertFalse(vm.isCustomFilteringActive)
        composeTestRule.onNodeWithTag("verb_mode_card_meaning").performScrollTo().assertIsDisplayed()

        // Verify quick preset count computation for boundary 100
        val opts100 = SmartFolderEngine.buildQuickRangeOptions(100)
        assertEquals(listOf("ALL", "1-20", "20-40", "40-60", "60-80", "80-100"), opts100.map { it.key })
    }
}
