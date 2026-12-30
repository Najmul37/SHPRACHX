package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.database.ThemaEntity
import com.example.data.database.VocabThemaLinkEntity
import com.example.data.database.VocabularyEntity
import com.example.ui.theme.MyApplicationTheme
import com.example.view.ThemaCreatorEngine
import com.example.view.TopicPracticeScreen
import com.example.viewmodel.GermanLingoViewModel
import com.example.viewmodel.RenameThemaResult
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
class CompactThemaSelectorAndEditTest {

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

    private fun createViewModel(
        themas: List<ThemaEntity>,
        vocab: List<VocabularyEntity>,
        links: List<VocabThemaLinkEntity>
    ): Pair<AppDatabase, GermanLingoViewModel> {
        val db = Room.inMemoryDatabaseBuilder(application, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        database = db
        AppDatabase.overrideInstanceForTesting(db)
        runBlocking {
            db.vocabularyDao().insertVocabulary(vocab)
            db.themaDao().insertThemas(themas)
            db.vocabThemaLinkDao().insertLinks(links)
        }
        val vm = registerVm(GermanLingoViewModel(application))
        awaitCondition {
            vm.allVocabulary.value.size >= vocab.count { !it.isDeleted } &&
                vm.allThemas.value.size >= themas.count { !it.isDeleted } &&
                vm.allVocabThemaLinks.value.size >= links.size
        }
        return db to vm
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

    private fun makeWord(id: Int, word: String, level: String, thema: ThemaEntity) = VocabularyEntity(
        id = id,
        word = word,
        englishMeaning = "eng_$word",
        banglaMeaning = "ban_$word",
        partOfSpeech = "Noun",
        cefrLevel = level,
        topic = "OriginalTopic_$id",
        exampleSentence = "Beispiel $word.",
        exampleTranslation = "Example $word.",
        article = "der",
        themaId = thema.themaId,
        themaName = thema.themaName,
        themaNumber = thema.themaNumber,
        learnedSequence = id.toLong(),
        isArchived = true
    )

    @Test
    fun fortyThemen_compactSelectorHidesCards_searchByNameAndNumber_preservesSelection() {
        val sampleNames = listOf(
            "Familie", "Literature", "Kommunikation", "Feiern und Partys", "Freizeit"
        )
        val themas = (1..40).map { num ->
            val name = sampleNames.getOrElse(num - 1) { "Kapitel $num" }
            ThemaEntity(
                themaId = "b1-$num",
                cefrLevel = "B1",
                themaNumber = num,
                themaName = name
            )
        }
        val vocab = themas.mapIndexed { idx, th -> makeWord(idx + 1, "Wort${idx + 1}", "B1", th) }
        val links = themas.mapIndexed { idx, th ->
            VocabThemaLinkEntity(
                vocabId = idx + 1,
                themaId = th.themaId,
                cefrLevel = "B1",
                themaNumber = th.themaNumber,
                themaName = th.themaName
            )
        }

        val (_, vm) = createViewModel(themas, vocab, links)

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                TopicPracticeScreen(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("topic_level_chip_B1").performClick()
        composeTestRule.waitForIdle()

        // Main screen shows compact selected Thema field, NOT all 40 Thema cards
        composeTestRule.onNodeWithText("Familie — Thema 01").assertIsDisplayed()
        composeTestRule.onNodeWithText("40 Themen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("topic_thema_card_B1_02").assertDoesNotExist()
        composeTestRule.onNodeWithTag("topic_thema_card_B1_40").assertDoesNotExist()
        composeTestRule.onNodeWithTag("topic_create_new_thema_btn").assertIsDisplayed()

        // Open selector sheet & search by number "02" -> select Literature
        composeTestRule.onNodeWithTag("topic_thema_selector_field").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("thema_selector_sheet").assertIsDisplayed()

        composeTestRule.onNodeWithTag("thema_selector_search_input").performTextReplacement("02")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("thema_option_row_B1_02").assertIsDisplayed()
        composeTestRule.onNodeWithTag("thema_option_row_B1_01").assertDoesNotExist()

        // Clear search and search by name "liter"
        composeTestRule.onNodeWithTag("thema_selector_search_clear_btn").performClick()
        composeTestRule.onNodeWithTag("thema_selector_search_input").performTextReplacement("LITER")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("thema_option_row_B1_02").performClick()
        composeTestRule.waitForIdle()

        // Sheet closes & compact field displays Literature — Thema 02
        composeTestRule.onNodeWithTag("thema_selector_sheet").assertDoesNotExist()
        composeTestRule.onNodeWithText("Literature — Thema 02").assertIsDisplayed()

        // Re-open, type non-matching query -> friendly empty state, close -> Literature stays selected
        composeTestRule.onNodeWithTag("topic_thema_selector_field").performClick()
        composeTestRule.onNodeWithTag("thema_selector_search_input").performTextReplacement("zzzzzz")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("No Themen match \"zzzzzz\"").assertIsDisplayed()
        composeTestRule.onNodeWithTag("thema_selector_close_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Literature — Thema 02").assertIsDisplayed()

        // Helper unit verification for Thema search matching
        assertTrue(ThemaCreatorEngine.matchesThemaSearchQuery(themas[1], "2"))
        assertTrue(ThemaCreatorEngine.matchesThemaSearchQuery(themas[1], "thema 02"))
        assertTrue(ThemaCreatorEngine.matchesThemaSearchQuery(themas[3], "feiern"))
        assertFalse(ThemaCreatorEngine.matchesThemaSearchQuery(themas[1], "99"))
    }

    @Test
    fun editThema_updatesEverywhere_preservesIdLevelNumberAndVocab_blocksDuplicates() {
        val th1 = ThemaEntity("b1-id-1", "B1", 1, "Familie")
        val th2 = ThemaEntity("b1-id-2", "B1", 2, "Literature")
        val thA2 = ThemaEntity("a2-id-1", "A2", 1, "Reisen")
        val w1 = makeWord(1, "der Bruder", "B1", th1)
        val w2 = makeWord(2, "das Buch", "B1", th2)
        val w3 = makeWord(3, "der Zug", "A2", thA2)
        val links = listOf(
            VocabThemaLinkEntity(1, th1.themaId, "B1", 1, th1.themaName),
            VocabThemaLinkEntity(2, th2.themaId, "B1", 2, th2.themaName),
            VocabThemaLinkEntity(3, thA2.themaId, "A2", 1, thA2.themaName)
        )

        val (db, vm) = createViewModel(listOf(th1, th2, thA2), listOf(w1, w2, w3), links)

        // 1. Direct validation: duplicate in same level rejected
        var dupRes: RenameThemaResult? = null
        vm.renameThemaSafely(th2, "  familie ") { dupRes = it }
        awaitCondition { dupRes != null }
        assertFalse(dupRes!!.success)
        assertTrue(dupRes!!.errorMessage!!.contains("already exists", ignoreCase = true))

        // 2. Same name from different level (A2 "Reisen") allowed in B1!
        var crossLevelRes: RenameThemaResult? = null
        vm.renameThemaSafely(th2, "Reisen") { crossLevelRes = it }
        awaitCondition { crossLevelRes != null }
        assertTrue(crossLevelRes!!.success)

        // Check DB: ID, Level, Number, and Vocabulary fields unchanged; themaName updated across all 3 tables
        val updatedThema = runBlocking { db.themaDao().getThemaById("b1-id-2")!! }
        val updatedWord = runBlocking { db.vocabularyDao().getVocabularyById(2)!! }
        val updatedLinks = runBlocking { db.vocabThemaLinkDao().getLinksForThema("b1-id-2") }
        assertEquals("b1-id-2", updatedThema.themaId)
        assertEquals("B1", updatedThema.cefrLevel)
        assertEquals(2, updatedThema.themaNumber)
        assertEquals("Reisen", updatedThema.themaName)
        assertEquals("Reisen", updatedWord.themaName)
        assertEquals("OriginalTopic_2", updatedWord.topic)
        assertEquals(2L, updatedWord.learnedSequence)
        assertEquals("Reisen", updatedLinks.single().themaName)
        assertEquals(3, runBlocking { db.themaDao().getAllThemasDirect().size })

        // 3. UI Edit via selected Thema three-dot menu + duplicate rejection in dialog
        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                TopicPracticeScreen(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("topic_level_chip_B1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("selected_thema_menu_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("selected_thema_edit_action").performClick()
        composeTestRule.waitForIdle()

        // Duplicate name disables Save and shows error
        composeTestRule.onNodeWithTag("edit_thema_name_input").performTextReplacement("Reisen")
        composeTestRule.onNodeWithTag("confirm_edit_thema_btn").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("edit_thema_name_error").assertIsDisplayed()

        // Cancel leaves name untouched
        composeTestRule.onNodeWithTag("cancel_edit_thema_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Familie — Thema 01").assertIsDisplayed()

        // Edit and Save new name
        composeTestRule.onNodeWithTag("selected_thema_menu_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("selected_thema_edit_action").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("edit_thema_name_input").performTextReplacement("Familie & Alltag")
        composeTestRule.onNodeWithTag("confirm_edit_thema_btn").performClick()

        awaitCondition {
            vm.allThemas.value.firstOrNull { it.themaId == "b1-id-1" }?.themaName == "Familie & Alltag"
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Familie & Alltag — Thema 01").assertIsDisplayed()
    }

    @Test
    fun deleteThema_fromSheetMenu_showsWordCountConfirmation_andPreservesVocabulary() {
        val th1 = ThemaEntity("b1-del-1", "B1", 1, "Medien")
        val th2 = ThemaEntity("b1-del-2", "B1", 2, "Sport")
        val words = listOf(
            makeWord(10, "die Zeitung", "B1", th1),
            makeWord(11, "das Radio", "B1", th1),
            makeWord(12, "der Ball", "B1", th2)
        )
        val links = words.map {
            VocabThemaLinkEntity(it.id, it.themaId, "B1", it.themaNumber, it.themaName)
        }

        val (db, vm) = createViewModel(listOf(th1, th2), words, links)

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                TopicPracticeScreen(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("topic_level_chip_B1").performClick()
        composeTestRule.onNodeWithTag("topic_thema_selector_field").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("thema_selector_list")
            .performScrollToNode(hasTestTag("thema_option_menu_B1_01"))
        composeTestRule.onNodeWithTag("thema_option_menu_B1_01").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("thema_option_delete_B1_01").performClick()
        composeTestRule.waitForIdle()

        // Confirmation clearly shows Thema name and exact word count ("2 words")
        composeTestRule.onNodeWithTag("delete_thema_dialog_message")
            .assertIsDisplayed()
            .assertTextContains("Medien", substring = true)
            .assertTextContains("2 words", substring = true)

        composeTestRule.onNodeWithTag("confirm_delete_thema_btn").performClick()
        awaitCondition {
            vm.allThemas.value.none { it.themaId == "b1-del-1" }
        }
        composeTestRule.waitForIdle()

        // Vocabulary records remain completely intact & Sport shifts cleanly to Thema 01
        val remainingVocab = runBlocking { db.vocabularyDao().getAllVocabularyDirect() }
        assertEquals(3, remainingVocab.size)
        assertTrue(remainingVocab.none { it.isDeleted })
        composeTestRule.onNodeWithText("Sport — Thema 01").assertIsDisplayed()
    }
}
