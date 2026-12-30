package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.database.ThemaEntity
import com.example.data.database.VocabThemaLinkEntity
import com.example.data.database.VocabularyEntity
import com.example.view.ThemaCreatorEngine
import com.example.view.TopicPracticeEngine
import com.example.viewmodel.CreateThemaResult
import com.example.viewmodel.GermanLingoViewModel
import com.example.viewmodel.RenameThemaResult
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemaNumberingAndRenumberingTest {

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

    private fun clearSharedPrefs() {
        application.getSharedPreferences("deutsch_lingo_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
        application.getSharedPreferences("GermanLingoPrefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    private fun registerVm(vm: GermanLingoViewModel): GermanLingoViewModel {
        viewModelStore.put("vm_${System.nanoTime()}", vm)
        return vm
    }

    private fun awaitCondition(timeoutMs: Long = 5000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            Thread.sleep(20)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Condition timed out after ${timeoutMs}ms", predicate())
    }

    private fun makeWord(id: Int, word: String, level: String, thema: ThemaEntity? = null) = VocabularyEntity(
        id = id,
        word = word,
        englishMeaning = "en_$word",
        banglaMeaning = "bn_$word",
        partOfSpeech = "Noun",
        cefrLevel = level,
        topic = "orig_topic_$id",
        exampleSentence = "Bsp $word",
        exampleTranslation = "Ex $word",
        article = "der",
        themaId = thema?.themaId.orEmpty(),
        themaName = thema?.themaName.orEmpty(),
        themaNumber = thema?.themaNumber ?: 0,
        learnedSequence = id.toLong(),
        isArchived = true
    )

    private fun buildDbAndVm(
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
            if (vocab.isNotEmpty()) db.vocabularyDao().insertVocabulary(vocab)
            if (themas.isNotEmpty()) db.themaDao().insertThemas(themas)
            if (links.isNotEmpty()) db.vocabThemaLinkDao().insertLinks(links)
        }
        val vm = registerVm(GermanLingoViewModel(application))
        awaitCondition {
            vm.allVocabulary.value.size >= vocab.count { !it.isDeleted } &&
                vm.allThemas.value.size >= themas.count { !it.isDeleted } &&
                vm.allVocabThemaLinks.value.size >= links.size
        }
        return db to vm
    }

    private fun fiveB1Themas(): Triple<List<ThemaEntity>, List<VocabularyEntity>, List<VocabThemaLinkEntity>> {
        val names = listOf("Familie", "Literature", "Kommunikation", "Freizeit", "Reisen")
        val themas = names.mapIndexed { idx, name ->
            ThemaEntity(
                themaId = "stable-b1-${idx + 1}",
                cefrLevel = "B1",
                themaNumber = idx + 1,
                themaName = name,
                createdAt = 1000L + idx
            )
        }
        val vocab = themas.mapIndexed { idx, t -> makeWord(idx + 1, "Wort${idx + 1}", "B1", t) }
        val links = themas.mapIndexed { idx, t ->
            VocabThemaLinkEntity(idx + 1, t.themaId, "B1", t.themaNumber, t.themaName, 1000L + idx)
        }
        return Triple(themas, vocab, links)
    }

    @Test
    fun caseA_deleteFirstThema_shiftsRemainingAndReusesNextNumber_preservesIdsAndVocab() {
        val (themas, vocab, links) = fiveB1Themas()
        val extraWord = makeWord(99, "NeuWort", "B1")
        val (db, vm) = buildDbAndVm(themas, vocab + extraWord, links)

        // Delete Thema 01 (Familie)
        vm.deleteThemaSafely(themas[0])
        awaitCondition {
            vm.allThemas.value.size == 4 &&
                vm.allThemas.value.map { it.themaNumber } == listOf(1, 2, 3, 4)
        }

        val activeAfter = runBlocking { db.themaDao().getActiveThemasForLevel("B1") }
        assertEquals(listOf("Literature", "Kommunikation", "Freizeit", "Reisen"), activeAfter.map { it.themaName })
        assertEquals(listOf(1, 2, 3, 4), activeAfter.map { it.themaNumber })
        // Stable IDs did NOT change
        assertEquals(
            listOf("stable-b1-2", "stable-b1-3", "stable-b1-4", "stable-b1-5"),
            activeAfter.map { it.themaId }
        )

        // Vocabulary records remain intact & shifted Themen's vocab/links have updated display numbers
        val allVocab = runBlocking { db.vocabularyDao().getAllVocabularyDirect() }
        assertEquals(6, allVocab.size)
        assertTrue(allVocab.none { it.isDeleted })
        val litWord = allVocab.first { it.id == 2 }
        assertEquals("stable-b1-2", litWord.themaId)
        assertEquals(1, litWord.themaNumber)
        val litLink = runBlocking { db.vocabThemaLinkDao().getLinksForThema("stable-b1-2") }.single()
        assertEquals(1, litLink.themaNumber)
        // Word from deleted Thema 01 is preserved and unassigned
        val famWord = allVocab.first { it.id == 1 }
        assertEquals("", famWord.themaId)
        assertEquals(0, famWord.themaNumber)

        // Create new Thema -> receives 05 (not 06!)
        var createdRes: CreateThemaResult? = null
        vm.createThemaFromExistingVocabulary("B1", "New Thema", setOf(99)) { createdRes = it }
        awaitCondition { createdRes != null }
        assertTrue(createdRes!!.success)
        assertEquals(5, createdRes!!.createdThema!!.themaNumber)
        awaitCondition { vm.allThemas.value.size == 5 }
        assertEquals(6, ThemaCreatorEngine.computeNextThemaNumber(vm.allThemas.value, "B1"))
    }

    @Test
    fun caseB_deleteMiddleThema_shiftsOnlyFollowingThemen_andNextIs05() {
        val (themas, vocab, links) = fiveB1Themas()
        val extraWord = makeWord(99, "NeuMitte", "B1")
        val (db, vm) = buildDbAndVm(themas, vocab + extraWord, links)

        // Delete Thema 03 (Kommunikation)
        vm.deleteThemaSafely(themas[2])
        awaitCondition {
            vm.allThemas.value.size == 4 &&
                vm.allThemas.value.map { it.themaNumber } == listOf(1, 2, 3, 4)
        }

        val active = runBlocking { db.themaDao().getActiveThemasForLevel("B1") }
        assertEquals(listOf("Familie", "Literature", "Freizeit", "Reisen"), active.map { it.themaName })
        assertEquals(
            listOf("stable-b1-1", "stable-b1-2", "stable-b1-4", "stable-b1-5"),
            active.map { it.themaId }
        )

        // Verify Freizeit (was 04, now 03) keeps word 4 and Reisen (was 05, now 04) keeps word 5
        assertEquals(listOf(4), TopicPracticeEngine.filterTopicWords(vm.allVocabulary.value, "B1", "stable-b1-4", vm.allVocabThemaLinks.value).map { it.id })
        assertEquals(listOf(5), TopicPracticeEngine.filterTopicWords(vm.allVocabulary.value, "B1", "stable-b1-5", vm.allVocabThemaLinks.value).map { it.id })
        assertEquals(3, runBlocking { db.vocabularyDao().getVocabularyById(4)!! }.themaNumber)
        assertEquals(4, runBlocking { db.vocabularyDao().getVocabularyById(5)!! }.themaNumber)

        // Create next Thema -> becomes 05
        var createdRes: CreateThemaResult? = null
        vm.createThemaFromExistingVocabulary("B1", "Gesundheit", setOf(99)) { createdRes = it }
        awaitCondition { createdRes != null }
        assertEquals(5, createdRes!!.createdThema!!.themaNumber)
    }

    @Test
    fun caseC_deleteLast_andConsecutiveDeletes_andDeleteAllInLevel() {
        val (themas, vocab, links) = fiveB1Themas()
        val extra = makeWord(90, "WortNeu", "B1")
        val (_, vm) = buildDbAndVm(themas.take(3), vocab.take(3) + extra, links.take(3))

        // Delete last (Thema 03) -> next created must be 03
        vm.deleteThemaSafely(themas[2])
        awaitCondition { vm.allThemas.value.size == 2 }
        assertEquals(listOf(1, 2), vm.allThemas.value.map { it.themaNumber })

        var r3: CreateThemaResult? = null
        vm.createThemaFromExistingVocabulary("B1", "Ersatz", setOf(90)) { r3 = it }
        awaitCondition { r3 != null }
        assertEquals(3, r3!!.createdThema!!.themaNumber)

        // Delete multiple consecutively (01 then shifted 01 then last)
        vm.deleteThemaSafely(themas[0])
        awaitCondition { vm.allThemas.value.size == 2 && vm.allThemas.value.map { it.themaNumber } == listOf(1, 2) }
        vm.deleteThemaSafely(themas[1])
        awaitCondition { vm.allThemas.value.size == 1 && vm.allThemas.value.single().themaNumber == 1 }
        vm.deleteThemaSafely(r3!!.createdThema!!)
        awaitCondition { vm.allThemas.value.isEmpty() }

        // Delete all -> creating a new Thema starts fresh at Thema 01!
        var fresh: CreateThemaResult? = null
        vm.createThemaFromExistingVocabulary("B1", "Neustart", setOf(1)) { fresh = it }
        awaitCondition { fresh != null }
        assertEquals(1, fresh!!.createdThema!!.themaNumber)
    }

    @Test
    fun levelIsolation_editKeepsNumber_persistenceAfterRestart_andConcurrentCreationNoDuplicates() {
        val a2T1 = ThemaEntity("a2-1", "A2", 1, "A2 Eins", 100L)
        val a2T2 = ThemaEntity("a2-2", "A2", 2, "A2 Zwei", 101L)
        val b1T1 = ThemaEntity("b1-1", "B1", 1, "B1 Eins", 102L)
        val b1T2 = ThemaEntity("b1-2", "B1", 2, "B1 Zwei", 103L)
        val b1T3 = ThemaEntity("b1-3", "B1", 3, "B1 Drei", 104L)
        val vocab = listOf(
            makeWord(1, "w1", "A2", a2T1),
            makeWord(2, "w2", "A2", a2T2),
            makeWord(3, "w3", "B1", b1T1),
            makeWord(4, "w4", "B1", b1T2),
            makeWord(5, "w5", "B1", b1T3),
            makeWord(6, "free1", "B1"),
            makeWord(7, "free2", "B1"),
            makeWord(8, "free3", "B1")
        )
        val links = listOf(
            VocabThemaLinkEntity(1, "a2-1", "A2", 1, "A2 Eins", 100L),
            VocabThemaLinkEntity(2, "a2-2", "A2", 2, "A2 Zwei", 101L),
            VocabThemaLinkEntity(3, "b1-1", "B1", 1, "B1 Eins", 102L),
            VocabThemaLinkEntity(4, "b1-2", "B1", 2, "B1 Zwei", 103L),
            VocabThemaLinkEntity(5, "b1-3", "B1", 3, "B1 Drei", 104L)
        )
        val (db, vm) = buildDbAndVm(listOf(a2T1, a2T2, b1T1, b1T2, b1T3), vocab, links)

        // Delete B1 Thema 01 -> A2 MUST remain completely untouched!
        vm.deleteThemaSafely(b1T1)
        awaitCondition {
            vm.allThemas.value.none { it.themaId == "b1-1" } &&
                vm.allThemas.value.firstOrNull { it.themaId == "b1-2" }?.themaNumber == 1
        }
        val a2After = runBlocking { db.themaDao().getActiveThemasForLevel("A2") }
        assertEquals(listOf("a2-1" to 1, "a2-2" to 2), a2After.map { it.themaId to it.themaNumber })

        // Edit B1 Thema 02 name -> number stays 02 and ID stays "b1-3"
        var renameRes: RenameThemaResult? = null
        vm.renameThemaSafely(b1T3.copy(themaNumber = 2), "B1 Drei Neu") { renameRes = it }
        awaitCondition { renameRes != null }
        assertTrue(renameRes!!.success)
        assertEquals("b1-3", renameRes!!.updatedThema!!.themaId)
        assertEquals(2, renameRes!!.updatedThema!!.themaNumber)
        assertEquals("B1 Drei Neu", renameRes!!.updatedThema!!.themaName)

        // Fire 3 concurrent creations in B1 -> must yield unique consecutive numbers 3, 4, 5!
        var r1: CreateThemaResult? = null
        var r2: CreateThemaResult? = null
        var r3: CreateThemaResult? = null
        vm.createThemaFromExistingVocabulary("B1", "Parallel A", setOf(6)) { r1 = it }
        vm.createThemaFromExistingVocabulary("B1", "Parallel B", setOf(7)) { r2 = it }
        vm.createThemaFromExistingVocabulary("B1", "Parallel C", setOf(8)) { r3 = it }
        awaitCondition { r1 != null && r2 != null && r3 != null }
        val assignedNumbers = listOf(
            r1!!.createdThema!!.themaNumber,
            r2!!.createdThema!!.themaNumber,
            r3!!.createdThema!!.themaNumber
        ).sorted()
        assertEquals(listOf(3, 4, 5), assignedNumbers)

        // Simulate app restart with a fresh ViewModel attached to same DB -> numbering persists
        val restartedVm = registerVm(GermanLingoViewModel(application))
        awaitCondition { restartedVm.allThemas.value.size == 7 }
        val b1Persisted = restartedVm.allThemas.value.filter { it.cefrLevel == "B1" }.sortedBy { it.themaNumber }
        assertEquals(listOf(1, 2, 3, 4, 5), b1Persisted.map { it.themaNumber })
        assertFalse(b1Persisted.any { it.themaId == "b1-1" })
        assertEquals("B1 Drei Neu", b1Persisted.first { it.themaId == "b1-3" }.themaName)
    }

    @Test
    fun legacyGapRepair_onCreate_compactsExistingGapsBeforeAssigningNext() {
        // Simulate legacy data where Thema 01 was previously deleted leaving 02 and 04
        val legacyDeleted = ThemaEntity("b2-del", "B2", 1, "Old Deleted", 10L, isDeleted = true)
        val legacy2 = ThemaEntity("b2-2", "B2", 2, "Arbeit", 20L)
        val legacy4 = ThemaEntity("b2-4", "B2", 4, "Kultur", 30L)
        val vocab = listOf(
            makeWord(1, "der Job", "B2", legacy2),
            makeWord(2, "die Kunst", "B2", legacy4),
            makeWord(3, "das Gesetz", "B2")
        )
        val links = listOf(
            VocabThemaLinkEntity(1, "b2-2", "B2", 2, "Arbeit", 20L),
            VocabThemaLinkEntity(2, "b2-4", "B2", 4, "Kultur", 30L)
        )
        val (db, vm) = buildDbAndVm(listOf(legacyDeleted, legacy2, legacy4), vocab, links)

        var res: CreateThemaResult? = null
        vm.createThemaFromExistingVocabulary("B2", "Politik", setOf(3)) { res = it }
        awaitCondition { res != null }
        assertTrue(res!!.success)
        assertEquals(3, res!!.createdThema!!.themaNumber)

        val activeB2 = runBlocking { db.themaDao().getActiveThemasForLevel("B2") }
        assertEquals(listOf(1, 2, 3), activeB2.map { it.themaNumber })
        assertEquals(listOf("b2-2", "b2-4", res!!.createdThema!!.themaId), activeB2.map { it.themaId })
        assertEquals(1, runBlocking { db.vocabularyDao().getVocabularyById(1)!! }.themaNumber)
        assertEquals(2, runBlocking { db.vocabularyDao().getVocabularyById(2)!! }.themaNumber)
        assertEquals(3, runBlocking { db.vocabularyDao().getVocabularyById(3)!! }.themaNumber)
    }
}
