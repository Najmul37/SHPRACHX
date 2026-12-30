package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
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
import com.example.view.TopicPracticeEngine
import com.example.view.TopicPracticeScreen
import com.example.viewmodel.CreateThemaResult
import com.example.viewmodel.GermanLingoViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
class CreateThemaFromVocabTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var application: Application
    private var database: AppDatabase? = null
    private val viewModelStore = ViewModelStore()
    private val tempFiles = mutableListOf<File>()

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
        tempFiles.forEach { it.delete() }
        tempFiles.clear()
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

    private fun sampleWord(
        id: Int,
        word: String,
        english: String,
        bangla: String = "",
        level: String = "A2",
        pos: String = "Noun",
        topic: String = "General",
        themaId: String = "",
        themaName: String = "",
        themaNumber: Int = 0,
        isDeleted: Boolean = false
    ) = VocabularyEntity(
        id = id,
        word = word,
        englishMeaning = english,
        banglaMeaning = bangla,
        partOfSpeech = pos,
        cefrLevel = level,
        topic = topic,
        exampleSentence = "Beispiel mit $word.",
        exampleTranslation = "Example with $english.",
        themaId = themaId,
        themaName = themaName,
        themaNumber = themaNumber,
        isDeleted = isDeleted
    )

    // Test A: Level filtering + 20 unassigned available vs 10 already assigned + excluding other levels & deleted
    @Test
    fun scenarioA_levelFiltering_separates20AvailableAnd10Assigned_excludesOtherLevelsAndDeleted() {
        val themaA2 = ThemaEntity(
            themaId = "th-a2-1",
            cefrLevel = "A2",
            themaNumber = 1,
            themaName = "Alltag"
        )
        val themaB1 = ThemaEntity(
            themaId = "th-b1-1",
            cefrLevel = "B1",
            themaNumber = 1,
            themaName = "Arbeit"
        )

        val vocab = mutableListOf<VocabularyEntity>()
        val links = mutableListOf<VocabThemaLinkEntity>()

        // 20 unassigned A2 words
        for (i in 1..20) {
            vocab.add(sampleWord(id = i, word = "Wort$i", english = "word $i", level = "A2"))
        }
        // 10 assigned A2 words (7 with themaId + link, 3 link-only)
        for (i in 21..30) {
            val attachDirect = i <= 27
            vocab.add(
                sampleWord(
                    id = i,
                    word = "Besetzt$i",
                    english = "occupied $i",
                    level = "A2",
                    themaId = if (attachDirect) themaA2.themaId else "",
                    themaName = if (attachDirect) themaA2.themaName else "",
                    themaNumber = if (attachDirect) themaA2.themaNumber else 0
                )
            )
            links.add(
                VocabThemaLinkEntity(
                    vocabId = i,
                    themaId = themaA2.themaId,
                    cefrLevel = "A2",
                    themaNumber = 1,
                    themaName = themaA2.themaName
                )
            )
        }
        // Noise: A1 unassigned, B1 assigned, deleted A2 word
        vocab.add(sampleWord(id = 101, word = "A1Haus", english = "house", level = "A1"))
        vocab.add(sampleWord(id = 102, word = "B1Büro", english = "office", level = "B1", themaId = themaB1.themaId, themaName = themaB1.themaName, themaNumber = 1))
        vocab.add(sampleWord(id = 103, word = "Gelöscht", english = "deleted", level = "A2", isDeleted = true))

        val partition = ThemaCreatorEngine.partitionLevelVocabulary(
            allVocab = vocab,
            allThemas = listOf(themaA2, themaB1),
            allLinks = links,
            selectedLevel = "A2"
        )

        assertEquals(20, partition.availableWords.size)
        assertEquals(10, partition.assignedWords.size)
        assertTrue(partition.availableWords.all { it.cefrLevel == "A2" && !it.isDeleted && it.id in 1..20 })
        assertTrue(partition.assignedWords.all { it.vocab.cefrLevel == "A2" && !it.vocab.isDeleted && it.vocab.id in 21..30 })
        assertTrue(partition.availableWords.none { it.id in setOf(101, 102, 103) })
        assertTrue(partition.assignedWords.none { it.vocab.id in setOf(101, 102, 103) })
    }

    // Test B: Search by German word (umlauts, whitespace, case-insensitive)
    @Test
    fun scenarioB_searchByGermanWord_handlesUmlautsWhitespaceAndCase() {
        val thema = ThemaEntity(themaId = "th-1", cefrLevel = "A2", themaNumber = 1, themaName = "Gesundheit")
        val partition = ThemaCreatorEngine.partitionLevelVocabulary(
            allVocab = listOf(
                sampleWord(1, "das Büro", "the office", "অফিস", level = "A2"),
                sampleWord(2, "die Gesundheit", "the health", "স্বাস্থ্য", level = "A2", themaId = "th-1", themaName = "Gesundheit", themaNumber = 1),
                sampleWord(3, "der Bahnhof", "the train station", "রেল স্টেশন", level = "A2")
            ),
            allThemas = listOf(thema),
            allLinks = emptyList(),
            selectedLevel = "A2"
        )

        val buroResult = ThemaCreatorEngine.filterPartitionBySearch(partition, "  BÜRO ")
        assertEquals(listOf("das Büro"), buroResult.availableWords.map { it.word })
        assertTrue(buroResult.assignedWords.isEmpty())

        val gesundResult = ThemaCreatorEngine.filterPartitionBySearch(partition, "gesund")
        assertTrue(gesundResult.availableWords.isEmpty())
        assertEquals(listOf("die Gesundheit"), gesundResult.assignedWords.map { it.vocab.word })
    }

    // Test C: Search by English meaning
    @Test
    fun scenarioC_searchByEnglishMeaning_matchesAvailableAndAssigned() {
        val thema = ThemaEntity(themaId = "th-1", cefrLevel = "A2", themaNumber = 1, themaName = "Medizin")
        val partition = ThemaCreatorEngine.partitionLevelVocabulary(
            allVocab = listOf(
                sampleWord(1, "das Krankenhaus", "the hospital", "হাসপাতাল", level = "A2"),
                sampleWord(2, "die Apotheke", "the pharmacy", "ফার্মেসি", level = "A2"),
                sampleWord(3, "der Arzt", "hospital doctor", "ডাক্তার", level = "A2", themaId = "th-1", themaName = "Medizin", themaNumber = 1)
            ),
            allThemas = listOf(thema),
            allLinks = emptyList(),
            selectedLevel = "A2"
        )

        val res = ThemaCreatorEngine.filterPartitionBySearch(partition, "HOSPITAL")
        assertEquals(listOf(1), res.availableWords.map { it.id })
        assertEquals(listOf(3), res.assignedWords.map { it.vocab.id })
    }

    // Test D: Search by Bengali meaning
    @Test
    fun scenarioD_searchByBengaliMeaning_matchesUnicodeAccurately() {
        val thema = ThemaEntity(themaId = "th-1", cefrLevel = "A2", themaNumber = 1, themaName = "Gesundheit")
        val partition = ThemaCreatorEngine.partitionLevelVocabulary(
            allVocab = listOf(
                sampleWord(1, "die Gesundheit", "health", "স্বাস্থ্য ও সুস্থতা", level = "A2"),
                sampleWord(2, "das Medikament", "medicine", "ওষুধ", level = "A2"),
                sampleWord(3, "das Fieber", "fever", "জ্বর ও স্বাস্থ্য সমস্যা", level = "A2", themaId = "th-1", themaName = "Gesundheit", themaNumber = 1)
            ),
            allThemas = listOf(thema),
            allLinks = emptyList(),
            selectedLevel = "A2"
        )

        val res = ThemaCreatorEngine.filterPartitionBySearch(partition, "স্বাস্থ্য")
        assertEquals(listOf(1), res.availableWords.map { it.id })
        assertEquals(listOf(3), res.assignedWords.map { it.vocab.id })
    }

    // Test E: Search preserves selected words across search query changes & clearing
    @Test
    fun scenarioE_searchPreservesSelectedWordsAcrossFilterAndClear() {
        val avail = (1..6).map { idx ->
            sampleWord(
                id = idx,
                word = if (idx <= 5) "Apfel$idx" else "Zebra6",
                english = if (idx <= 5) "apple $idx" else "zebra",
                bangla = if (idx <= 5) "আপেল" else "জেব্রা",
                level = "A2"
            )
        }
        val (_, vm) = createViewModel(initialVocab = avail)

        composeTestRule.setContent {
            MyApplicationTheme {
                TopicPracticeScreen(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("topic_level_chip_A2").performClick()
        composeTestRule.onNodeWithTag("topic_create_new_thema_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Select words 1..5
        for (id in 1..5) {
            composeTestRule.onNodeWithTag("create_thema_vocab_list")
                .performScrollToNode(hasTestTag("create_thema_avail_row_$id"))
            composeTestRule.onNodeWithTag("create_thema_avail_row_$id").performClick()
        }
        composeTestRule.onNodeWithTag("create_thema_selected_count")
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("5 Words Selected").assertIsDisplayed()

        // Search to hide words 1..5 and show only Zebra6 (#6)
        composeTestRule.onNodeWithTag("create_thema_search_input")
            .performTextReplacement("Zebra6")
        composeTestRule.waitForIdle()

        // Selection count stays 5!
        composeTestRule.onNodeWithText("5 Words Selected").assertIsDisplayed()

        // Select word 6 while filtered -> becomes 6
        composeTestRule.onNodeWithTag("create_thema_avail_row_6").performClick()
        composeTestRule.onNodeWithText("6 Words Selected").assertIsDisplayed()

        // Clear search and deselect word 6 -> original 5 words remain checked
        composeTestRule.onNodeWithTag("create_thema_search_clear_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("create_thema_vocab_list")
            .performScrollToNode(hasTestTag("create_thema_avail_row_6"))
        composeTestRule.onNodeWithTag("create_thema_avail_row_6").performClick()

        composeTestRule.onNodeWithText("5 Words Selected").assertIsDisplayed()
        for (id in 1..5) {
            composeTestRule.onNodeWithTag("create_thema_vocab_list")
                .performScrollToNode(hasTestTag("create_thema_checkbox_$id"))
            composeTestRule.onNodeWithTag("create_thema_checkbox_$id").assertIsOn()
        }
    }

    // Test F: Already-assigned words display Thema info and are strictly unselectable
    @Test
    fun scenarioF_alreadyAssignedWords_showThemaInfoAndCannotBeSelected() {
        val thema1 = ThemaEntity(themaId = "th-a2-1", cefrLevel = "A2", themaNumber = 1, themaName = "Reisen")
        val thema2 = ThemaEntity(themaId = "th-a2-2", cefrLevel = "A2", themaNumber = 2, themaName = "Verkehr")
        val assignedWord = sampleWord(
            id = 50,
            word = "der Zug",
            english = "the train",
            bangla = "ট্রেন",
            level = "A2",
            themaId = thema1.themaId,
            themaName = thema1.themaName,
            themaNumber = 1
        )
        val links = listOf(
            VocabThemaLinkEntity(vocabId = 50, themaId = thema1.themaId, cefrLevel = "A2", themaNumber = 1, themaName = thema1.themaName),
            VocabThemaLinkEntity(vocabId = 50, themaId = thema2.themaId, cefrLevel = "A2", themaNumber = 2, themaName = thema2.themaName)
        )
        val (_, vm) = createViewModel(
            initialVocab = listOf(assignedWord),
            initialThemas = listOf(thema1, thema2),
            initialLinks = links
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                TopicPracticeScreen(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("topic_level_chip_A2").performClick()
        composeTestRule.onNodeWithTag("topic_create_new_thema_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("create_thema_vocab_list")
            .performScrollToNode(hasTestTag("create_thema_assigned_row_50"))

        composeTestRule.onNodeWithTag("create_thema_blocked_checkbox_50")
            .assertIsNotEnabled()
            .assertIsOff()
        composeTestRule.onNodeWithText("🚫 Cannot select", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("A2 — Thema 01: Reisen", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("A2 — Thema 02: Verkehr", substring = true).assertIsDisplayed()

        // Tapping blocked row or checkbox must not select anything
        composeTestRule.onNodeWithTag("create_thema_assigned_row_50").performClick()
        composeTestRule.onNodeWithText("0 Words Selected").assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_thema_submit_btn").assertIsNotEnabled()
    }

    // Test G: Multi-selection accuracy, per-level duplicate name check, and concurrent assignment protection
    @Test
    fun scenarioG_multiSelection_duplicateNameRules_andConcurrentConflictSafety() {
        val existingA2 = ThemaEntity(themaId = "th-a2-1", cefrLevel = "A2", themaNumber = 1, themaName = "Einkaufen")
        val w1 = sampleWord(1, "das Brot", "bread", level = "A2")
        val w2 = sampleWord(2, "die Milch", "milk", level = "A2")
        val w3 = sampleWord(3, "der Käse", "cheese", level = "A2")
        val wB1 = sampleWord(4, "der Einkauf", "purchase", level = "B1")
        val wExisting = sampleWord(5, "der Laden", "shop", level = "A2", themaId = existingA2.themaId, themaName = existingA2.themaName, themaNumber = 1)

        val (db, vm) = createViewModel(
            initialVocab = listOf(w1, w2, w3, wB1, wExisting),
            initialThemas = listOf(existingA2),
            initialLinks = listOf(
                VocabThemaLinkEntity(vocabId = 5, themaId = existingA2.themaId, cefrLevel = "A2", themaNumber = 1, themaName = existingA2.themaName)
            )
        )

        // 1. Duplicate name in SAME level (A2) rejected
        var dupRes: CreateThemaResult? = null
        vm.createThemaFromExistingVocabulary("A2", "  einkaufen ", setOf(1)) { dupRes = it }
        awaitCondition { dupRes != null }
        assertFalse(dupRes!!.success)
        assertTrue(dupRes!!.errorMessage!!.contains("already exists", ignoreCase = true))

        // 2. Same name in DIFFERENT level (B1) allowed!
        var diffLevelRes: CreateThemaResult? = null
        vm.createThemaFromExistingVocabulary("B1", "Einkaufen", setOf(4)) { diffLevelRes = it }
        awaitCondition { diffLevelRes != null }
        assertTrue(diffLevelRes!!.success)
        assertEquals("B1", diffLevelRes!!.createdThema!!.cefrLevel)
        assertEquals(1, diffLevelRes!!.createdThema!!.themaNumber)

        // 3. Concurrent conflict: word #5 is already assigned -> aborts cleanly with invalidatedIds
        var conflictRes: CreateThemaResult? = null
        vm.createThemaFromExistingVocabulary("A2", "Frühstück", setOf(1, 5)) { conflictRes = it }
        awaitCondition { conflictRes != null }
        assertFalse(conflictRes!!.success)
        assertEquals(setOf(5), conflictRes!!.invalidatedIds)

        // Ensure w1 remained untouched after aborted conflict
        val w1AfterConflict = runBlocking { db.vocabularyDao().getVocabularyById(1)!! }
        assertEquals("", w1AfterConflict.themaId)

        // 4. Selecting only w1 and w2 attaches ONLY w1 and w2, leaving w3 unassigned
        var okRes: CreateThemaResult? = null
        vm.createThemaFromExistingVocabulary("A2", "Frühstück", setOf(1, 2)) { okRes = it }
        awaitCondition { okRes != null }
        assertTrue(okRes!!.success)
        assertEquals(2, okRes!!.assignedCount)

        val allAfter = runBlocking { db.vocabularyDao().getAllVocabularyDirect() }
        val dbW1 = allAfter.first { it.id == 1 }
        val dbW2 = allAfter.first { it.id == 2 }
        val dbW3 = allAfter.first { it.id == 3 }
        assertEquals(okRes!!.createdThema!!.themaId, dbW1.themaId)
        assertEquals(okRes!!.createdThema!!.themaId, dbW2.themaId)
        assertEquals("", dbW3.themaId)
    }

    // Test H: Independent monotonic per-level Thema numbering
    @Test
    fun scenarioH_independentPerLevelThemaNumbering_isSequentialAndMonotonic() {
        val a1t1 = ThemaEntity(themaId = "a1-1", cefrLevel = "A1", themaNumber = 1, themaName = "One")
        val a1t2 = ThemaEntity(themaId = "a1-2", cefrLevel = "A1", themaNumber = 2, themaName = "Two")
        val vocab = listOf(
            sampleWord(1, "A1Wort", "a1word", level = "A1", themaId = "a1-1", themaName = "One", themaNumber = 1),
            sampleWord(2, "A1Wort2", "a1word2", level = "A1", themaId = "a1-2", themaName = "Two", themaNumber = 2),
            sampleWord(10, "A2Eins", "a2one", level = "A2"),
            sampleWord(11, "A2Zwei", "a2two", level = "A2"),
            sampleWord(12, "A2Drei", "a2three", level = "A2"),
            sampleWord(20, "B1Eins", "b1one", level = "B1")
        )
        val (_, vm) = createViewModel(initialVocab = vocab, initialThemas = listOf(a1t1, a1t2))

        // First A2 Thema -> Thema 01 (independent of A1 having 2 Themen)
        var r1: CreateThemaResult? = null
        vm.createThemaFromExistingVocabulary("A2", "A2 Thema A", setOf(10)) { r1 = it }
        awaitCondition { r1 != null }
        assertEquals(1, r1!!.createdThema!!.themaNumber)

        // Second A2 Thema -> Thema 02
        var r2: CreateThemaResult? = null
        vm.createThemaFromExistingVocabulary("A2", "A2 Thema B", setOf(11)) { r2 = it }
        awaitCondition { r2 != null }
        assertEquals(2, r2!!.createdThema!!.themaNumber)

        // Delete Thema 01 safely -> remaining A2 Thema B shifts to 01 with same stable ID, next becomes 02
        vm.deleteThemaSafely(r1!!.createdThema!!)
        awaitCondition {
            vm.allThemas.value.none { it.themaId == r1!!.createdThema!!.themaId } &&
                vm.allThemas.value.firstOrNull { it.themaId == r2!!.createdThema!!.themaId }?.themaNumber == 1
        }
        val shiftedB = vm.allThemas.value.first { it.themaId == r2!!.createdThema!!.themaId }
        assertEquals(1, shiftedB.themaNumber)
        assertEquals(r2!!.createdThema!!.themaId, shiftedB.themaId)

        var r3: CreateThemaResult? = null
        vm.createThemaFromExistingVocabulary("A2", "A2 Thema C", setOf(12)) { r3 = it }
        awaitCondition { r3 != null }
        assertEquals(2, r3!!.createdThema!!.themaNumber)

        // First B1 Thema -> Thema 01
        var b1Res: CreateThemaResult? = null
        vm.createThemaFromExistingVocabulary("B1", "B1 Thema A", setOf(20)) { b1Res = it }
        awaitCondition { b1Res != null }
        assertEquals(1, b1Res!!.createdThema!!.themaNumber)
    }

    // Test I: Persistence, zero field mutation/duplication, TopicPractice visibility & backup/restore
    @Test
    fun scenarioI_persistence_preservesOriginalVocabFields_andSurvivesBackupRestore() {
        val original = VocabularyEntity(
            id = 77,
            word = "die Gesundheit",
            englishMeaning = "the health",
            banglaMeaning = "স্বাস্থ্য",
            partOfSpeech = "Noun",
            cefrLevel = "A2",
            topic = "Original Topic Category",
            pluralForm = "die Gesundheiten",
            exampleSentence = "Gesundheit ist wichtig.",
            exampleTranslation = "Health is important.",
            isArchived = true,
            learnedSequence = 42L
        )
        val (db, vm) = createViewModel(initialVocab = listOf(original))

        var res: CreateThemaResult? = null
        vm.createThemaFromExistingVocabulary("A2", "Körper & Gesundheit", setOf(77)) { res = it }
        awaitCondition { res?.success == true }
        val created = res!!.createdThema!!

        awaitCondition {
            TopicPracticeEngine.getValidThemasForLevel(
                vm.allThemas.value,
                vm.allVocabulary.value,
                "A2",
                vm.allVocabThemaLinks.value
            ).any { it.thema.themaId == created.themaId }
        }

        val storedList = runBlocking { db.vocabularyDao().getAllVocabularyDirect() }
        assertEquals(1, storedList.size)
        val stored = storedList.first()
        assertEquals(77, stored.id)
        assertEquals("die Gesundheit", stored.word)
        assertEquals("the health", stored.englishMeaning)
        assertEquals("স্বাস্থ্য", stored.banglaMeaning)
        assertEquals("Original Topic Category", stored.topic)
        assertEquals("die Gesundheiten", stored.pluralForm)
        assertEquals("Gesundheit ist wichtig.", stored.exampleSentence)
        assertTrue(stored.isArchived)
        assertEquals(42L, stored.learnedSequence)
        assertEquals(created.themaId, stored.themaId)
        assertEquals("Körper & Gesundheit", stored.themaName)

        // Export backup and restore into a wiped database
        val backupJson = runBlocking { vm.performAllDataExport() }
        assertTrue(backupJson.contains("Körper & Gesundheit"))

        // Tear down old VM and wipe DB, then restore from backupJson
        viewModelStore.clear()
        runBlocking {
            db.vocabularyDao().clearAll()
            db.themaDao().clearAllThemas()
            db.vocabThemaLinkDao().clearAllLinks()
        }
        val restoredVm = registerVm(GermanLingoViewModel(application))
        val restoreResult = runBlocking { restoredVm.performAllDataRestore(backupJson) }
        assertTrue(restoreResult.isSuccess)

        awaitCondition {
            TopicPracticeEngine.getValidThemasForLevel(
                restoredVm.allThemas.value,
                restoredVm.allVocabulary.value,
                "A2",
                restoredVm.allVocabThemaLinks.value
            ).any { it.thema.themaName == "Körper & Gesundheit" }
        }
        val restoredWords = TopicPracticeEngine.filterTopicWords(
            restoredVm.allVocabulary.value,
            "A2",
            created.themaId,
            restoredVm.allVocabThemaLinks.value
        )
        assertEquals(1, restoredWords.size)
        assertEquals("Original Topic Category", restoredWords.first().topic)
        assertEquals(42L, restoredWords.first().learnedSequence)
    }

    // Test J: Full Compose End-to-End flow inside TopicPracticeScreen -> Create New Thema -> Open in Topic Practice
    @Test
    fun scenarioJ_endToEndComposeFlow_createsThemaFromSearchAndLaunchesTopicPractice() {
        val w1 = sampleWord(1, "der Arzt", "doctor", "চিকিৎসা ডাক্তার", level = "A2", pos = "Noun")
        val w2 = sampleWord(2, "die Apotheke", "pharmacy", "ফার্মেসি", level = "A2", pos = "Noun")
        val w3 = sampleWord(3, "kaufen", "to buy", "কেনা", level = "A2", pos = "Verb")
        val (_, vm) = createViewModel(initialVocab = listOf(w1, w2, w3))

        composeTestRule.setContent {
            MyApplicationTheme {
                TopicPracticeScreen(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        // Step 1: Select A2 and tap Create New Thema
        composeTestRule.onNodeWithTag("topic_level_chip_A2").performClick()
        composeTestRule.onNodeWithTag("topic_create_new_thema_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Step 2: Verify auto-inherited Level badge
        composeTestRule.onNodeWithText("Selected Level: A2").assertIsDisplayed()

        // Step 3: Enter Thema name
        composeTestRule.onNodeWithTag("create_thema_name_input")
            .performTextInput("Gesundheit Basis")

        // Step 4: Search in Bengali ("চিকিৎসা") -> select w1
        composeTestRule.onNodeWithTag("create_thema_search_input")
            .performTextReplacement("চিকিৎসা")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("create_thema_avail_row_1").performClick()
        composeTestRule.onNodeWithText("1 Word Selected").assertIsDisplayed()

        // Step 5: Search in English ("pharmacy") -> select w2 (w1 stays selected!)
        composeTestRule.onNodeWithTag("create_thema_search_input")
            .performTextReplacement("pharmacy")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("create_thema_avail_row_2").performClick()
        composeTestRule.onNodeWithText("2 Words Selected").assertIsDisplayed()

        // Step 6: Create Thema
        composeTestRule.onNodeWithTag("create_thema_submit_btn")
            .assertIsEnabled()
            .performClick()

        // Wait for DB write & return to SETUP
        awaitCondition {
            vm.allThemas.value.any { it.cefrLevel == "A2" && it.themaName == "Gesundheit Basis" }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("create_thema_success_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("topic_thema_card_A2_01").assertIsDisplayed()

        // Step 7: Launch Topic Practice directly with the newly created Thema
        composeTestRule.onNodeWithTag("topic_start_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasText("Card 1 of", substring = true)).assertIsDisplayed()
    }
}
