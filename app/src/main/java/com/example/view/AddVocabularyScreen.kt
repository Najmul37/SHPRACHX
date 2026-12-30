package com.example.view

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.VocabularyEntity
import com.example.data.database.normalizeForDuplicateCheck
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Structured parsing state model
data class ParsedVocab(
    val level: String = "A1",
    val type: String = "Noun",
    val word: String = "",
    val pluralOrPerfekt: String = "",
    val english: String = "",
    val bangla: String = "",
    val example: String = "",
    val topic: String = "General"
)

data class BatchValidationResult(
    val readyToImport: List<VocabularyEntity> = emptyList(),
    val duplicates: List<Pair<VocabularyEntity, VocabularyEntity>> = emptyList(), // New, Existing
    val broken: List<Pair<Map<String, String>, String>> = emptyList() // Map, Error Message
)

fun parseStandardBlocks(text: String): List<Map<String, String>> {
    val records = mutableListOf<Map<String, String>>()
    var currentRecord = mutableMapOf<String, String>()
    val seenKeysInCurrent = mutableSetOf<String>()

    val lines = text.split("\n")
    for (rawLine in lines) {
        val line = rawLine.trim()
        if (line.isEmpty()) continue

        val colonIndex = line.indexOf(':')
        if (colonIndex == -1) continue

        val key = line.substring(0, colonIndex).trim().uppercase()
        val value = line.substring(colonIndex + 1).trim()

        if (seenKeysInCurrent.contains(key)) {
            if (currentRecord.isNotEmpty() && currentRecord.containsKey("WORD")) {
                records.add(currentRecord)
                currentRecord = mutableMapOf()
                seenKeysInCurrent.clear()
            }
        }

        currentRecord[key] = value
        seenKeysInCurrent.add(key)
    }

    if (currentRecord.isNotEmpty() && currentRecord.containsKey("WORD")) {
        records.add(currentRecord)
    }

    return records
}

fun getSingleCleanTemplate(type: String): String {
    return when (type.lowercase()) {
        "noun" -> """
WORD: der Tisch
PLURAL: die Tische
PATTERN: + -e
EN: table
BN: টেবিল
EXAMPLE: Der Tisch ist groß. / The table is large.
LEVEL: A1
""".trimIndent()
        "verb" -> """
WORD: machen
PRÄT: machte
PERFEKT: hat gemacht
EN: to do / make
BN: করা
GRAMMAR: Object + Akk
EXAMPLE: Ich mache Hausaufgaben. / I do homework.
LEVEL: A1
""".trimIndent()
        "adjective" -> """
WORD: gut
COMPARATIVE: besser
SUPERLATIVE: am besten
EN: good
BN: ভালো
EXAMPLE: Milch ist gut für Kinder. / Milk is good for children.
LEVEL: A1
""".trimIndent()
        else -> """
WORD: schnell
EN: fast / quickly
BN: দ্রুত
EXAMPLE: Er läuft schnell. / He runs fast.
TYPE: Adverb
LEVEL: A1
""".trimIndent()
    }
}

fun getSingleEmptyTemplate(type: String): String {
    return when (type.lowercase()) {
        "noun" -> """
WORD: 
PLURAL: 
PATTERN: 
EN: 
BN: 
EXAMPLE:  / 
LEVEL: A1
""".trimIndent()
        "verb" -> """
WORD: 
PRÄT: 
PERFEKT: 
EN: 
BN: 
GRAMMAR: 
EXAMPLE:  / 
LEVEL: A1
""".trimIndent()
        "adjective" -> """
WORD: 
COMPARATIVE: 
SUPERLATIVE: 
EN: 
BN: 
EXAMPLE:  / 
LEVEL: A1
""".trimIndent()
        else -> """
WORD: 
EN: 
BN: 
EXAMPLE:  / 
TYPE: Other
LEVEL: A1
""".trimIndent()
    }
}

fun getBatchTemplate(type: String): String {
    return when (type.lowercase()) {
        "noun" -> """
WORD: das Buch
PLURAL: die Bücher
PATTERN: + umlaut + -er
EN: book
BN: বই
EXAMPLE: Das Buch ist interessant. / The book is interesting.
LEVEL: A1

WORD: der Hund
PLURAL: die Hunde
PATTERN: + -e
EN: dog
BN: কুকুর
EXAMPLE: Der Hund bellt laut. / The dog barks loudly.
LEVEL: A1
""".trimIndent()
        "verb" -> """
WORD: trinken
PRÄT: trank
PERFEKT: hat getrunken
EN: to drink
BN: পান করা
GRAMMAR: Object + Akk
EXAMPLE: Ich trinke Wasser. / I drink water.
LEVEL: A1

WORD: gehen
PRÄT: ging
PERFEKT: ist gegangen
EN: to go
BN: যাওয়া
GRAMMAR: zu + Dat
EXAMPLE: Wir gehen nach Hause. / We are going home.
LEVEL: A1
""".trimIndent()
        "adjective" -> """
WORD: alt
COMPARATIVE: älter
SUPERLATIVE: am ältesten
EN: old
BN: পুরাতন
EXAMPLE: Mein Opa ist sehr alt. / My grandpa is very old.
LEVEL: A1

WORD: groß
COMPARATIVE: größer
SUPERLATIVE: am größten
EN: big / tall / large
BN: বড়
EXAMPLE: Das Haus ist groß. / The house is big.
LEVEL: A2
""".trimIndent()
        else -> """
WORD: sehr
EN: very
BN: খুব
EXAMPLE: Sie ist sehr freundlich. / She is very friendly.
TYPE: Adverb
LEVEL: A1

WORD: mit
EN: with
BN: সাথে
EXAMPLE: Ich fahre mit dem Bus. / I go with the bus.
TYPE: Preposition
LEVEL: A1
""".trimIndent()
    }
}

fun validateBatch(
    rawText: String, 
    activeType: String,
    existingList: List<VocabularyEntity>
): BatchValidationResult {
    val blocks = parseStandardBlocks(rawText)
    val readyList = mutableListOf<VocabularyEntity>()
    val duplicateList = mutableListOf<Pair<VocabularyEntity, VocabularyEntity>>()
    val brokenList = mutableListOf<Pair<Map<String, String>, String>>()

    for (block in blocks) {
        val word = block["WORD"]?.trim() ?: ""
        if (word.isEmpty()) {
            brokenList.add(Pair(block, "Missing headword 'WORD'"))
            continue
        }

        val en = block["EN"]?.trim() ?: block["ENGLISH"]?.trim() ?: ""
        val bn = block["BN"]?.trim() ?: block["BANGLA"]?.trim() ?: ""
        if (en.isEmpty() && bn.isEmpty()) {
            brokenList.add(Pair(block, "Missing translation meaning (need English 'EN' or Bangla 'BN')"))
            continue
        }

        val level = block["LEVEL"]?.trim()?.uppercase() ?: "A1"
        val levelCode = when (level) {
            "A1" -> 1
            "A2" -> 2
            "B1" -> 3
            "B2" -> 4
            "C1" -> 5
            else -> 1
        }

        var exampleSentence = block["EXAMPLE"]?.trim() ?: ""
        var exampleTranslation = ""
        if (exampleSentence.contains("/")) {
            val parts = exampleSentence.split("/")
            exampleSentence = parts[0].trim()
            exampleTranslation = parts.subList(1, parts.size).joinToString("/").trim()
        }

        val partOfSpeech = when (activeType.lowercase()) {
            "noun" -> "Noun"
            "verb" -> "Verb"
            "adjective" -> "Adjective"
            else -> {
                val rawType = block["TYPE"]?.trim() ?: "Other"
                rawType.substring(0, 1).uppercase() + rawType.substring(1).lowercase()
            }
        }

        val entity = VocabularyEntity(
            word = word,
            englishMeaning = en,
            banglaMeaning = bn,
            partOfSpeech = partOfSpeech,
            cefrLevel = level,
            exampleSentence = exampleSentence,
            exampleTranslation = exampleTranslation,
            levelCode = levelCode,
            topic = block["TOPIC"]?.trim() ?: com.example.data.database.detectTopic(word, en, bn),
            article = if (partOfSpeech == "Noun") {
                val lowerWord = word.lowercase()
                when {
                    lowerWord.startsWith("der ") -> "der"
                    lowerWord.startsWith("die ") -> "die"
                    lowerWord.startsWith("das ") -> "das"
                    else -> ""
                }
            } else "",
            pluralForm = block["PLURAL"]?.trim() ?: "",
            perfektForm = block["PERFEKT"]?.trim() ?: "",
            praeteritumForm = block["PRÄT"]?.trim() ?: block["PRÄTERITUM"]?.trim() ?: "",
            comparativeForm = block["COMPARATIVE"]?.trim() ?: "",
            superlativeForm = block["SUPERLATIVE"]?.trim() ?: "",
            grammarForm = block["GRAMMAR"]?.trim() ?: ""
        )

        // Check duplicate
        val normWord = normalizeForDuplicateCheck(word)
        val existing = existingList.firstOrNull { normalizeForDuplicateCheck(it.word) == normWord }
        if (existing != null) {
            duplicateList.add(Pair(entity, existing))
        } else {
            readyList.add(entity)
        }
    }

    return BatchValidationResult(readyList, duplicateList, brokenList)
}

// List of realistic mock words generated by simulated AI Gemini
fun simulateAIGenerateWords(topic: String, level: String): List<VocabularyEntity> {
    val t = topic.trim().lowercase()
    val levelCode = when (level.uppercase()) {
        "A1" -> 1
        "A2" -> 2
        "B1" -> 3
        "B2" -> 4
        "C1" -> 5
        else -> 1
    }
    
    return when {
        t.contains("food") || t.contains("essen") || t.contains("drink") || t.contains("mahl") || t.contains("nutrition") -> {
            listOf(
                VocabularyEntity(
                    word = "das Frühstück",
                    englishMeaning = "breakfast",
                    banglaMeaning = "সকালের নাস্তা",
                    partOfSpeech = "Noun",
                    cefrLevel = level.uppercase(),
                    exampleSentence = "Das Frühstück ist die wichtigste Mahlzeit des Tages.",
                    exampleTranslation = "Breakfast is the most important meal of the day.",
                    exampleTranslationBangla = "সকালের নাস্তা দিনের সবচেয়ে গুরুত্বপূর্ণ খাবার।",
                    levelCode = levelCode,
                    article = "das",
                    pluralForm = "die Frühstücke",
                    topic = "Food"
                ),
                VocabularyEntity(
                    word = "kochen",
                    englishMeaning = "to cook",
                    banglaMeaning = "রান্না করা",
                    partOfSpeech = "Verb",
                    cefrLevel = level.uppercase(),
                    exampleSentence = "Wir kochen heute ein köstliches Abendessen.",
                    exampleTranslation = "We are cooking a delicious dinner today.",
                    exampleTranslationBangla = "আমরা আজ একটি সুস্বাদু রাতের খাবার রান্না করছি।",
                    levelCode = levelCode,
                    perfektForm = "hat gekocht",
                    topic = "Food"
                )
            )
        }
        t.contains("travel") || t.contains("reise") || t.contains("fahr") || t.contains("station") || t.contains("trip") -> {
            listOf(
                VocabularyEntity(
                    word = "der Bahnhof",
                    englishMeaning = "railway station",
                    banglaMeaning = "রেলওয়ে স্টেশন",
                    partOfSpeech = "Noun",
                    cefrLevel = level.uppercase(),
                    exampleSentence = "Der Zug kommt pünktlich am Bahnhof an.",
                    exampleTranslation = "The train arrives on time at the station.",
                    exampleTranslationBangla = "ট্রেনটি সময়মতো স্টেশনে পৌঁছায়।",
                    levelCode = levelCode,
                    article = "der",
                    pluralForm = "die Bahnhöfe",
                    topic = "Travel"
                ),
                VocabularyEntity(
                    word = "buchen",
                    englishMeaning = "to book",
                    banglaMeaning = "বুক করা",
                    partOfSpeech = "Verb",
                    cefrLevel = level.uppercase(),
                    exampleSentence = "Ich möchte ein Zimmer für drei Nächte buchen.",
                    exampleTranslation = "I would like to book a room for three nights.",
                    exampleTranslationBangla = "আমি তিন রাতের জন্য একটি রুম বুক করতে চাই।",
                    levelCode = levelCode,
                    perfektForm = "hat gebucht",
                    topic = "Travel"
                )
            )
        }
        t.contains("health") || t.contains("krank") || t.contains("doctor") || t.contains("arzt") || t.contains("medicine") -> {
            listOf(
                VocabularyEntity(
                    word = "die Medizin",
                    englishMeaning = "medicine",
                    banglaMeaning = "ঔষধ",
                    partOfSpeech = "Noun",
                    cefrLevel = level.uppercase(),
                    exampleSentence = "Diese Medizin hilft gegen starke Kopfschmerzen.",
                    exampleTranslation = "This medicine helps against severe headache.",
                    exampleTranslationBangla = "এই ঔষধটি তীব্র মাথায়েথার উপশম করে।",
                    levelCode = levelCode,
                    article = "die",
                    pluralForm = "die Medizinen",
                    topic = "Health"
                ),
                VocabularyEntity(
                    word = "fühlen",
                    englishMeaning = "to feel",
                    banglaMeaning = "অনুভব করা",
                    partOfSpeech = "Verb",
                    cefrLevel = level.uppercase(),
                    exampleSentence = "Ich fühle mich heute viel besser als gestern.",
                    exampleTranslation = "I feel much better today than yesterday.",
                    exampleTranslationBangla = "আমি আজ গতকালের চেয়ে অনেক ভালো অনুভব করছি।",
                    levelCode = levelCode,
                    perfektForm = "hat gefühlt",
                    topic = "Health"
                )
            )
        }
        else -> {
            // General Fallback
            listOf(
                VocabularyEntity(
                    word = "das Geschenk",
                    englishMeaning = "gift / present",
                    banglaMeaning = "উপহার",
                    partOfSpeech = "Noun",
                    cefrLevel = level.uppercase(),
                    exampleSentence = "Sie hat mir ein schönes Geschenk gegeben.",
                    exampleTranslation = "She gave me a beautiful gift.",
                    exampleTranslationBangla = "সে আমাকে একটি সুন্দর উপহার দিয়েছে।",
                    levelCode = levelCode,
                    article = "das",
                    pluralForm = "die Geschenke",
                    topic = "General"
                ),
                VocabularyEntity(
                    word = "schenken",
                    englishMeaning = "to gift / present",
                    banglaMeaning = "উপহার দেওয়া",
                    partOfSpeech = "Verb",
                    cefrLevel = level.uppercase(),
                    exampleSentence = "Ich schenke meinem Bruder ein Buch.",
                    exampleTranslation = "I am gifting my brother a book.",
                    exampleTranslationBangla = "আমি আমার ভাইকে একটি বই উপহার দিচ্ছি।",
                    levelCode = levelCode,
                    perfektForm = "hat geschenkt",
                    topic = "General"
                )
            )
        }
    }
}

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AddVocabularyScreen(
    viewModel: GermanLingoViewModel,
    modifier: Modifier = Modifier
) {
    val isDark = LocalThemeIsDark.current
    val coroutineScope = rememberCoroutineScope()

    // Tab tracking: manual, ai, batch, ocr, mix
    var activeImportTab by remember { mutableStateOf("manual") }

    val allVocabList by viewModel.allVocabulary.collectAsState()
    val allThemasList by viewModel.allThemas.collectAsState()
    val allVocabThemaLinksList by viewModel.allVocabThemaLinks.collectAsState()

    // --- FORM STATES FOR MIX IMPORT & SMART DUPLICATE REVIEW ---
    var mixSelectedLevel by remember { mutableStateOf("A1") }
    var mixThemaName by remember { mutableStateOf("") }
    var mixTargetExistingThemaId by remember { mutableStateOf<String?>(null) }
    var mixInputText by remember { mutableStateOf("") }
    var mixValidationResult by remember { mutableStateOf<MixValidationResult?>(null) }
    var mixSmartAnalysis by remember { mutableStateOf<SmartDuplicateAnalysis?>(null) }
    var mixSmartReviewItems by remember { mutableStateOf<List<SmartDuplicateItem>>(emptyList()) }
    var isApplyingSmartMix by remember { mutableStateOf(false) }
    var showSmartDeleteConfirmDialog by remember { mutableStateOf(false) }
    var mixErrorMessage by remember { mutableStateOf<String?>(null) }
    var mixSuccessMessage by remember { mutableStateOf<String?>(null) }

    // Sequential Save State Machine variables
    var pendingSaveList by remember { mutableStateOf<List<VocabularyEntity>>(emptyList()) }
    var currentDuplicateCheckIndex by remember { mutableStateOf(-1) }
    var duplicateAlertToShow by remember { mutableStateOf<VocabularyEntity?>(null) } // Existing vocab match
    var activeCardToSave by remember { mutableStateOf<VocabularyEntity?>(null) } // Current card attempted
    var isSuccessOverlayActive by remember { mutableStateOf(false) }

    // Common feedback outputs
    var importStatusMessage by remember { mutableStateOf<String?>(null) }
    var isSavingInProgress by remember { mutableStateOf(false) }
    var parsedCardsResult by remember { mutableStateOf<List<ParsedVocab>>(emptyList()) }
    var generatedJsonResult by remember { mutableStateOf("") }

    // --- FORM STATES FOR MANUAL IMPORT ---
    var manWord by remember { mutableStateOf("") }
    var manPOS by remember { mutableStateOf("Noun") }
    var manLevel by remember { mutableStateOf("A1") }
    var manEnglish by remember { mutableStateOf("") }
    var manBangla by remember { mutableStateOf("") }
    var manExtraForm by remember { mutableStateOf("") } // Plural / Perfekt
    var manExample by remember { mutableStateOf("") }
    var manTopic by remember { mutableStateOf("General") }

    // --- FORM STATES FOR AI GENERATE ---
    var aiPrompt by remember { mutableStateOf("Food and nutrition") }
    var aiLevel by remember { mutableStateOf("A1") }
    var aiGeneratedCards by remember { mutableStateOf<List<VocabularyEntity>>(emptyList()) }
    var isAiLoading by remember { mutableStateOf(false) }

    // --- FORM STATES FOR BATCH TEXT PASTE ---
    var rawInputText by remember { mutableStateOf("") }

    // --- STRUCTURED IMPORT TEMPLATE SYSTEM STATES ---
    var selectedSingleType by remember { mutableStateOf("noun") }
    var selectedBatchType by remember { mutableStateOf("noun") }
    
    var singleInputText by remember { mutableStateOf(getSingleCleanTemplate("noun")) }
    var batchInputText by remember { mutableStateOf(getBatchTemplate("noun")) }

    var singleValidationResult by remember { mutableStateOf<BatchValidationResult?>(null) }
    var batchValidationResult by remember { mutableStateOf<BatchValidationResult?>(null) }

    // --- FORM STATES FOR OCR SCAN ---
    var isOcrScanning by remember { mutableStateOf(false) }
    var ocrDetectedCards by remember { mutableStateOf<List<VocabularyEntity>>(emptyList()) }
    val scannerTransition = rememberInfiniteTransition(label = "OcrScannerTransition")
    val laserY by scannerTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "LaserY"
    )

    // Sequential DB insert loop with Duplicate Alert checker
    fun processNextInSaveList() {
        val list = pendingSaveList
        val idx = currentDuplicateCheckIndex
        if (list.isEmpty() || idx < 0 || idx >= list.size) {
            // Processing complete
            if (list.isNotEmpty()) {
                isSuccessOverlayActive = true
                val previewList = list.map { e ->
                    ParsedVocab(
                        level = e.cefrLevel,
                        type = e.partOfSpeech,
                        word = e.word,
                        pluralOrPerfekt = if (e.partOfSpeech.equals("Noun", ignoreCase = true)) e.pluralForm else e.perfektForm,
                        english = e.englishMeaning,
                        bangla = e.banglaMeaning,
                        example = "${e.exampleSentence} / ${e.exampleTranslation}",
                        topic = e.topic
                    )
                }
                parsedCardsResult = previewList
                generatedJsonResult = convertListToJson(previewList)
                importStatusMessage = "☁️ Synchronized: Successfully added ${list.size} active cards and synchronized with Firestore!"
            }
            pendingSaveList = emptyList()
            currentDuplicateCheckIndex = -1
            duplicateAlertToShow = null
            activeCardToSave = null
            isSavingInProgress = false
            return
        }

        val entityToSave = list[idx]
        val normWordToSave = normalizeForDuplicateCheck(entityToSave.word)

        // Query existing lists
        val existing = viewModel.allVocabulary.value.firstOrNull {
            normalizeForDuplicateCheck(it.word) == normWordToSave
        }

        if (existing != null) {
            // Duplicate detected - pause and summon alert
            duplicateAlertToShow = existing
            activeCardToSave = entityToSave
        } else {
            // Save cleanly
            viewModel.importVocabularies(listOf(entityToSave))
            currentDuplicateCheckIndex++
            processNextInSaveList()
        }
    }

    // Prepares entities list and runs the save loop
    fun initiateSaveOfEntities(entities: List<VocabularyEntity>) {
        if (entities.isEmpty()) return
        isSavingInProgress = true
        pendingSaveList = entities
        currentDuplicateCheckIndex = 0
        processNextInSaveList()
    }

    // Templates helper map
    val batchSampleTemplate = """
LEVEL: B1
TYPE: Noun
WORD: die Entscheidung
PLURAL: die Entscheidungen
ENGLISH: the decision
BANGLA: সিদ্ধান্ত
EXAMPLE: Das ist eine gute Entscheidung. / That is a good decision.
TOPIC: Life

LEVEL: A1
TYPE: Verb
WORD: trinken
PERFEKT: hat getrunken
ENGLISH: to drink
BANGLA: পান করা
EXAMPLE: Ich trinke gerne Wasser. / I like drinking water.
TOPIC: Food
""".trimIndent()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(if (isDark) DuoDarkBg else DuoNaturalBg)
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Owl Mascot Greeting Card header
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(20.dp))
                    .shadow(2.dp, RoundedCornerShape(20.dp))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(DuoGreen.copy(alpha = 0.15f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("🦉", fontSize = 34.sp)
                    }
                    
                    Spacer(modifier = Modifier.width(12.dp))
                    
                    Column {
                        Text(
                            text = "Import Registry",
                            fontWeight = FontWeight.Black,
                            fontSize = 20.sp,
                            color = DuoGreenDark
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Add new cards with standard duplicates checking. Powered by local databases and Firestore cloud sync backups!",
                            fontSize = 12.sp,
                            color = if (isDark) DuoDarkText.copy(alpha = 0.8f) else DuoGray,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        }

        // REDESIGNED TAB SWITCHER BAR (Duolingo Segments styling)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isDark) DuoDarkSurface else DuoSoftGray, RoundedCornerShape(12.dp))
                    .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(12.dp))
                    .padding(4.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    "manual" to "✍️ Manual",
                    "ai" to "🤖 AI Gen",
                    "batch" to "📚 Batch",
                    "ocr" to "📷 OCR",
                    "mix" to "🧩 Mix"
                ).forEach { (tabKey, tabLabel) ->
                    val isSelected = activeImportTab == tabKey
                    Box(
                        modifier = Modifier
                            .widthIn(min = 66.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isSelected) {
                                    if (isDark) DuoDarkCard else DuoSoftGray
                                } else {
                                    Color.Transparent
                                }
                            )
                            .border(
                                width = if (isSelected) 1.dp else 0.dp,
                                color = if (isSelected) (if (isDark) DuoDarkBorder else DuoLightGray) else Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { activeImportTab = tabKey }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("import_tab_$tabKey"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tabLabel,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false,
                            color = if (isSelected) DuoGreenDark else (if (isDark) DuoDarkText.copy(alpha = 0.6f) else DuoGray)
                        )
                    }
                }
            }
        }

        // --- TAB 1: SINGLE TEMPLATE IMPORT ---
        if (activeImportTab == "manual") {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(24.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "✍️ STRUCTURED SINGLE IMPORT", 
                            fontWeight = FontWeight.Bold, 
                            fontSize = 12.sp, 
                            color = DuoGreen
                        )

                        Text(
                            text = "1. SELECT VOCABULARY TYPE:", 
                            fontSize = 11.sp, 
                            fontWeight = FontWeight.Black, 
                            color = DuoGray
                        )

                        // 4 Type chips row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "noun" to "🧱 Noun",
                                "verb" to "🏃 Verb",
                                "adjective" to "✨ Adjective",
                                "other" to "🌀 Other"
                            ).forEach { (typeKey, label) ->
                                val isSelected = selectedSingleType == typeKey
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isSelected) DuoGreen.copy(alpha = 0.15f)
                                            else (if (isDark) DuoDarkSurface else DuoSoftGray)
                                        )
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) DuoGreen else (if (isDark) DuoDarkBorder else DuoLightGray),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            selectedSingleType = typeKey
                                            singleInputText = getSingleCleanTemplate(typeKey)
                                            // Reset validation result on type switch
                                            singleValidationResult = null
                                            importStatusMessage = null
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 10.sp,
                                        color = if (isSelected) DuoGreenDark else (if (isDark) DuoDarkText else DuoSlate)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "2. FILL/EDIT FORMAT:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = DuoGray
                        )

                        // Action Buttons Row: Empty Template, Example, Clear
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = {
                                    singleInputText = getSingleEmptyTemplate(selectedSingleType)
                                    singleValidationResult = null
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDark) DuoDarkSurface else DuoSoftGray,
                                    contentColor = if (isDark) Color.White else DuoSlate
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(36.dp),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("📄 Load Empty", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = {
                                    singleInputText = getSingleCleanTemplate(selectedSingleType)
                                    singleValidationResult = null
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDark) DuoDarkSurface else DuoSoftGray,
                                    contentColor = if (isDark) Color.White else DuoSlate
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(36.dp),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("💡 Load Example", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = {
                                    singleInputText = ""
                                    singleValidationResult = null
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDark) DuoDarkSurface else DuoSoftGray,
                                    contentColor = if (isDark) Color.White else DuoSlate
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(36.dp),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("🗑️ Clear", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // Structured Text Field
                        OutlinedTextField(
                            value = singleInputText,
                            onValueChange = {
                                singleInputText = it
                                // Clear validation on typing
                                singleValidationResult = null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .testTag("single_text_area"),
                            shape = RoundedCornerShape(12.dp),
                            textStyle = androidx.compose.ui.text.TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                                unfocusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                                focusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray,
                                unfocusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray,
                                focusedBorderColor = DuoGreen
                            )
                        )

                        // Validate Button
                        DuoButton(
                            onClick = {
                                singleValidationResult = validateBatch(
                                    rawText = singleInputText,
                                    activeType = selectedSingleType,
                                    existingList = viewModel.allVocabulary.value
                                )
                                importStatusMessage = null
                            },
                            backgroundColor = DuoGreen,
                            shadowColor = DuoGreenDark,
                            modifier = Modifier.fillMaxWidth().testTag("single_validate_btn")
                        ) {
                            Icon(Icons.Default.Verified, "Validate single")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("VALIDATE & PREVIEW", fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                }
            }

            // Preview UI Content if singleValidationResult is available
            if (singleValidationResult != null) {
                val result = singleValidationResult!!
                
                // 1. Broken result
                if (result.broken.isNotEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else Color(0xFFFFECEF)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.5.dp, DuoOrange, RoundedCornerShape(12.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("❌ FORMATTING ERROR DETECTED", fontWeight = FontWeight.Black, fontSize = 11.sp, color = DuoOrange)
                                Text(
                                    text = result.broken.first().second,
                                    fontSize = 13.sp,
                                    color = if (isDark) DuoDarkText else DuoSlate,
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Make sure your keys match spelling exactly (e.g., WORD:, EN:, BN:). Do not omit required fields.",
                                    fontSize = 11.sp,
                                    color = DuoGray
                                )
                            }
                        }
                    }
                }

                // 2. Duplicate Check Display
                if (result.duplicates.isNotEmpty()) {
                    val pair = result.duplicates.first()
                    val entityAttempted = pair.first
                    val existingEntity = pair.second

                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else Color(0xFFFFF7ED)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.5.dp, DuoOrange, RoundedCornerShape(12.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("⚠️ ", fontSize = 16.sp)
                                    Text("WORD ALREADY EXISTS", fontWeight = FontWeight.Black, fontSize = 12.sp, color = DuoOrange)
                                }
                                Text(
                                    text = "'${entityAttempted.word}' matches an existing item in database.",
                                    fontSize = 12.sp,
                                    color = if (isDark) DuoDarkText else DuoSlate
                                )

                                Card(
                                    colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkSurface else DuoSoftGray),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(existingEntity.word, fontWeight = FontWeight.Black, fontSize = 14.sp, color = DuoGreenDark)
                                        Text("Meaning: ${existingEntity.englishMeaning}", fontSize = 11.sp, color = DuoGray)
                                        Text("Level: ${existingEntity.cefrLevel} | Pos: ${existingEntity.partOfSpeech}", fontSize = 11.sp, color = DuoGray)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Open Existing Button
                                    Button(
                                        onClick = {
                                            viewModel.managerSearchQuery.value = existingEntity.word
                                            // Navigation back is triggered beautifully
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DuoBlue),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1.5f).height(36.dp)
                                    ) {
                                        Text("Open Existing", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }

                                    // Save anyway
                                    Button(
                                        onClick = {
                                            viewModel.importVocabularies(listOf(entityAttempted))
                                            isSuccessOverlayActive = true
                                            singleValidationResult = null
                                            singleInputText = getSingleCleanTemplate(selectedSingleType)
                                            importStatusMessage = "✔️ Saved duplicate card anyway successfully!"
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DuoGreen),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1.5f).height(36.dp)
                                    ) {
                                        Text("Save Anyway", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Valid Result Preview Card!
                if (result.readyToImport.isNotEmpty()) {
                    val readyVocab = result.readyToImport.first()
                    item {
                        Text(
                            text = "👀 LIVE FLASHCARD PREVIEW:",
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            color = DuoGreenDark,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(2.dp, DuoGreen, RoundedCornerShape(20.dp))
                                .shadow(2.dp, RoundedCornerShape(20.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Word + Badges
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = readyVocab.word,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 24.sp,
                                        color = DuoGreenDark
                                    )
                                    
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        // CEFR Badge
                                        Box(
                                            modifier = Modifier
                                                .background(DuoOrange, RoundedCornerShape(6.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(readyVocab.cefrLevel, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                        }

                                        // Part of speech
                                        Box(
                                            modifier = Modifier
                                                .background(DuoBlue, RoundedCornerShape(6.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(readyVocab.partOfSpeech, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                        }
                                    }
                                }

                                Divider(color = if (isDark) DuoDarkBorder else DuoLightGray)

                                // Meanings
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("ENGLISH", fontSize = 9.sp, fontWeight = FontWeight.Black, color = DuoGray)
                                        Text(readyVocab.englishMeaning, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = if (isDark) Color.White else DuoSlate)
                                    }

                                    if (readyVocab.banglaMeaning.isNotEmpty()) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("BANGLA", fontSize = 9.sp, fontWeight = FontWeight.Black, color = DuoGray)
                                            Text(readyVocab.banglaMeaning, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = if (isDark) Color.White else DuoSlate)
                                        }
                                    }
                                }

                                // Type custom details (plural, präteritum, comparative, etc.)
                                val detailsList = mutableListOf<Pair<String, String>>()
                                if (readyVocab.partOfSpeech == "Noun") {
                                    if (readyVocab.pluralForm.isNotEmpty()) detailsList.add(Pair("Plural Form", readyVocab.pluralForm))
                                } else if (readyVocab.partOfSpeech == "Verb") {
                                    if (readyVocab.praeteritumForm.isNotEmpty()) detailsList.add(Pair("Präteritum Form", readyVocab.praeteritumForm))
                                    if (readyVocab.perfektForm.isNotEmpty()) detailsList.add(Pair("Perfekt Form", readyVocab.perfektForm))
                                    if (readyVocab.grammarForm.isNotEmpty()) detailsList.add(Pair("Grammar Note", readyVocab.grammarForm))
                                } else if (readyVocab.partOfSpeech == "Adjective") {
                                    if (readyVocab.comparativeForm.isNotEmpty()) detailsList.add(Pair("Comparative", readyVocab.comparativeForm))
                                    if (readyVocab.superlativeForm.isNotEmpty()) detailsList.add(Pair("Superlative", readyVocab.superlativeForm))
                                }

                                if (detailsList.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (isDark) DuoDarkSurface else DuoSoftGray, RoundedCornerShape(8.dp))
                                            .padding(8.dp)
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            detailsList.forEach { (label, value) ->
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text("$label: ", fontSize = 11.sp, fontWeight = FontWeight.Black, color = DuoGray)
                                                    Text(value, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = DuoGreenDark)
                                                }
                                            }
                                        }
                                    }
                                }

                                // Example Sentence
                                if (readyVocab.exampleSentence.isNotEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(DuoBlue.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                                            .padding(10.dp)
                                    ) {
                                        Text("EXAMPLE GERMAN SENTENCE:", fontSize = 9.sp, fontWeight = FontWeight.Black, color = DuoBlue)
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(readyVocab.exampleSentence, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (isDark) Color.White else DuoSlate)
                                        if (readyVocab.exampleTranslation.isNotEmpty()) {
                                            Text(readyVocab.exampleTranslation, fontSize = 11.sp, color = DuoGray)
                                        }
                                    }
                                }

                                // Click Commit to Db Save button
                                DuoButton(
                                    onClick = {
                                        viewModel.importVocabularies(listOf(readyVocab))
                                        isSuccessOverlayActive = true
                                        // Reset single import setup
                                        singleValidationResult = null
                                        singleInputText = getSingleCleanTemplate(selectedSingleType)
                                        importStatusMessage = "✔️ Card successfully added to database!"
                                    },
                                    backgroundColor = DuoGreen,
                                    shadowColor = DuoGreenDark,
                                    modifier = Modifier.fillMaxWidth().testTag("single_import_save_btn")
                                ) {
                                    Icon(Icons.Default.CloudUpload, "Save single vocab")
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("CONFIRM & SAVE CARD", fontWeight = FontWeight.Black, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
        
        fun dummyUnused() {
            // Keep variables compiled
            val x = manWord
            val y = manPOS
            val z = manLevel
            val w = manEnglish
            val s = manBangla
            val f = manExtraForm
            val v = manExample
            val o = manTopic
        }

        // --- OLD MANUAL ENTRY HEADER ---
        if (false) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("MANUAL ENTRY FORM", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = DuoGreen)

                        // Word field
                        Text("GERMAN HEADWORD *", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                        OutlinedTextField(
                            value = manWord,
                            onValueChange = { manWord = it },
                            placeholder = { Text("e.g. machen or der Apfel", fontSize = 13.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("manual_word_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray,
                                unfocusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray
                            )
                        )

                        // Prefills helper for duplicate testing
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                manWord = "machen"
                                manPOS = "Verb"
                                manLevel = "A1"
                                manEnglish = "to do / make"
                                manBangla = "করা / তৈরি করা"
                                manExtraForm = "hat gemacht"
                                manExample = "Ich mache meine Hausaufgaben."
                                manTopic = "Daily Life"
                            }) {
                                Text("Prefill 'machen' (Verb)", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = {
                                manWord = "der Apfel"
                                manPOS = "Noun"
                                manLevel = "A1"
                                manEnglish = "apple"
                                manBangla = "আপেল"
                                manExtraForm = "die Äpfel"
                                manExample = "Ich esse einen Apfel."
                                manTopic = "Food"
                            }) {
                                Text("Prefill 'der Apfel' (Noun)", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // POS selector
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("PART OF SPEECH", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            manPOS = if (manPOS == "Noun") "Verb" else if (manPOS == "Verb") "Adjective" else "Noun"
                                        }
                                        .background(if (isDark) DuoDarkSurface else DuoSoftGray, RoundedCornerShape(8.dp))
                                        .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(8.dp))
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(manPOS, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Icon(Icons.Default.ArrowDropDown, "dropdown")
                                }
                            }
                            
                            Column(modifier = Modifier.weight(1f)) {
                                Text("CEFR LEVEL", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            manLevel = when (manLevel) {
                                                "A1" -> "A2"
                                                "A2" -> "B1"
                                                "B1" -> "B2"
                                                "B2" -> "C1"
                                                else -> "A1"
                                            }
                                        }
                                        .background(if (isDark) DuoDarkSurface else DuoSoftGray, RoundedCornerShape(8.dp))
                                        .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(8.dp))
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(manLevel, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = DuoOrange)
                                    Icon(Icons.Default.ArrowDropDown, "dropdown")
                                }
                            }
                        }

                        // Meaning English / Bangla
                        Text("ENGLISH MEANING *", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                        OutlinedTextField(
                            value = manEnglish,
                            onValueChange = { manEnglish = it },
                            placeholder = { Text("meaning in English", fontSize = 13.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("manual_english_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray,
                                unfocusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray
                            )
                        )

                        Text("BANGLA MEANING *", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                        OutlinedTextField(
                            value = manBangla,
                            onValueChange = { manBangla = it },
                            placeholder = { Text("meaning in Bangla", fontSize = 13.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("manual_bangla_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray,
                                unfocusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray
                            )
                        )

                        // Plural / Perfekt
                        Text(
                            text = if (manPOS == "Noun") "PLURAL FORM (optional)" else "PERFEKT FORM (optional)",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            color = DuoGray
                        )
                        OutlinedTextField(
                            value = manExtraForm,
                            onValueChange = { manExtraForm = it },
                            placeholder = { Text("e.g. die Äpfel or hat gemacht", fontSize = 13.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray,
                                unfocusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray
                            )
                        )

                        // Example sentence
                        Text("EXAMPLE GERMAN SENTENCE", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                        OutlinedTextField(
                            value = manExample,
                            onValueChange = { manExample = it },
                            placeholder = { Text("practical German context usage sentence...", fontSize = 13.sp) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray,
                                unfocusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray
                            )
                        )

                        // Topic tag
                        Text("TOPIC / CATEGORY TAG", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                        OutlinedTextField(
                            value = manTopic,
                            onValueChange = { manTopic = it },
                            placeholder = { Text("e.g. Food, Travel, General", fontSize = 13.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray,
                                unfocusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray
                            )
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Submit Button
                        DuoButton(
                            onClick = {
                                if (manWord.trim().isEmpty() || manEnglish.trim().isEmpty() || manBangla.trim().isEmpty()) {
                                    importStatusMessage = "⚠️ Headword, English and Bangla meanings must not be empty!"
                                    return@DuoButton
                                }

                                val levelCode = when (manLevel.uppercase()) {
                                    "A1" -> 1
                                    "A2" -> 2
                                    "B1" -> 3
                                    "B2" -> 4
                                    "C1" -> 5
                                    else -> 1
                                }

                                var article = ""
                                if (manPOS.equals("Noun", ignoreCase = true)) {
                                    val low = manWord.lowercase()
                                    if (low.startsWith("der ")) article = "der"
                                    else if (low.startsWith("die ")) article = "die"
                                    else if (low.startsWith("das ")) article = "das"
                                }

                                val entity = VocabularyEntity(
                                    word = manWord.trim(),
                                    englishMeaning = manEnglish.trim(),
                                    banglaMeaning = manBangla.trim(),
                                    partOfSpeech = manPOS,
                                    cefrLevel = manLevel,
                                    exampleSentence = manExample.trim(),
                                    exampleTranslation = manEnglish.trim(),
                                    exampleTranslationBangla = manBangla.trim(),
                                    article = article,
                                    pluralForm = if (manPOS.equals("Noun", ignoreCase = true)) manExtraForm.trim() else "",
                                    perfektForm = if (manPOS.equals("Verb", ignoreCase = true)) manExtraForm.trim() else "",
                                    levelCode = levelCode,
                                    topic = if (manTopic.trim().lowercase() == "general" || manTopic.isBlank()) {
                                        com.example.data.database.detectTopic(manWord, manEnglish, manBangla)
                                    } else {
                                        manTopic.trim()
                                    }
                                )

                                initiateSaveOfEntities(listOf(entity))
                            },
                            backgroundColor = DuoGreen,
                            shadowColor = DuoGreenDark,
                            modifier = Modifier.fillMaxWidth().testTag("manual_save_btn")
                        ) {
                            Icon(Icons.Default.Save, "Save vocabulary card")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SAVE SINGLE CARD", fontWeight = FontWeight.Black, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        // --- TAB 2: AI GEMINI GENERATE SIMULATOR ---
        if (activeImportTab == "ai") {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(24.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("🤖 AI GEMINI FLASHCARD CONSTRUCTOR", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = DuoBlue)

                        Text("ENTER TOPIC / PROMPT", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                        OutlinedTextField(
                            value = aiPrompt,
                            onValueChange = { aiPrompt = it },
                            placeholder = { Text("e.g. Travel / Dining / Hospital terms", fontSize = 13.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("ai_prompt_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray,
                                unfocusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray
                            )
                        )

                        Text("CEFR LEVEL COGNITIVE SCALE", fontSize = 10.sp, fontWeight = FontWeight.Black, color = DuoGray)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    aiLevel = when (aiLevel) {
                                        "A1" -> "A2"
                                        "A2" -> "B1"
                                        "B1" -> "B2"
                                        "B2" -> "C1"
                                        else -> "A1"
                                    }
                                }
                                .background(if (isDark) DuoDarkSurface else DuoSoftGray, RoundedCornerShape(8.dp))
                                .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(8.dp))
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(aiLevel, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = DuoOrange)
                            Icon(Icons.Default.ArrowDropDown, "dropdown")
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Generate Button
                        DuoButton(
                            onClick = {
                                isAiLoading = true
                                coroutineScope.launch {
                                    delay(1200) // simulated loading
                                    aiGeneratedCards = simulateAIGenerateWords(aiPrompt, aiLevel)
                                    isAiLoading = false
                                }
                            },
                            backgroundColor = DuoBlue,
                            shadowColor = DuoBlueDark,
                            enabled = !isAiLoading,
                            modifier = Modifier.fillMaxWidth().testTag("ai_generate_btn")
                        ) {
                            if (isAiLoading) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("CONSTRUCTING SYLLABUS...", fontWeight = FontWeight.Black, fontSize = 13.sp)
                            } else {
                                Icon(Icons.Default.AutoAwesome, "AI Sparkles")
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("CONSTRUCT AI VOCABULARY", fontWeight = FontWeight.Black, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            // AI Generated card previews
            if (aiGeneratedCards.isNotEmpty()) {
                item {
                    Text(
                        text = "AI GENERATED OFFERS (${aiGeneratedCards.size}):",
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        color = DuoBlueDark
                    )
                }

                items(
                    items = aiGeneratedCards,
                    key = { it.id },
                    contentType = { "ai_generated_card" }
                ) { card ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, DuoBlue.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = card.word,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp,
                                    color = DuoGreenDark
                                )
                                Text(
                                    text = "[${card.partOfSpeech} - ${card.cefrLevel}]",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DuoGray
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("English: ${card.englishMeaning}", fontSize = 12.sp, color = if (isDark) DuoDarkText else DuoSlate)
                            Text("Bangla: ${card.banglaMeaning}", fontSize = 12.sp, color = DuoOrange)
                        }
                    }
                }

                item {
                    DuoButton(
                        onClick = {
                            initiateSaveOfEntities(aiGeneratedCards)
                        },
                        backgroundColor = DuoGreen,
                        shadowColor = DuoGreenDark,
                        modifier = Modifier.fillMaxWidth().testTag("ai_save_all_btn")
                    ) {
                        Icon(Icons.Default.CloudDownload, "save ai cards")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("IMPORT AI WORDS", fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }
                }
            }
        }

        // --- TAB 3: STRUCTURED BATCH TAB ---
        if (activeImportTab == "batch") {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(24.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "📦 STRUCTURED BATCH IMPORT (20+ ITEMS)", 
                            fontWeight = FontWeight.Bold, 
                            fontSize = 12.sp, 
                            color = DuoBlue
                        )

                        Text(
                            text = "1. SELECT BATCH CATEGORY FORMAT:", 
                            fontSize = 11.sp, 
                            fontWeight = FontWeight.Black, 
                            color = DuoGray
                        )

                        // 4 Type chips row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "noun" to "🧱 Nouns",
                                "verb" to "🏃 Verbs",
                                "adjective" to "✨ Adjectives",
                                "other" to "🌀 Others"
                            ).forEach { (typeKey, label) ->
                                val isSelected = selectedBatchType == typeKey
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isSelected) DuoBlue.copy(alpha = 0.15f)
                                            else (if (isDark) DuoDarkSurface else DuoSoftGray)
                                        )
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) DuoBlue else (if (isDark) DuoDarkBorder else DuoLightGray),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            selectedBatchType = typeKey
                                            batchInputText = getBatchTemplate(typeKey)
                                            batchValidationResult = null
                                            importStatusMessage = null
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 10.sp,
                                        color = if (isSelected) DuoBlue else (if (isDark) DuoDarkText else DuoSlate)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "2. FILL OR PASTE ENTRIES (Separate entries with an empty line):",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = DuoGray
                        )

                        // Action Buttons Row: Empty, Example, Clear
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = {
                                    // Generate empty multiple entries
                                    batchInputText = (1..3).joinToString("\n\n") { getSingleEmptyTemplate(selectedBatchType) }
                                    batchValidationResult = null
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDark) DuoDarkSurface else DuoSoftGray,
                                    contentColor = if (isDark) Color.White else DuoSlate
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1.2f).height(36.dp),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("📄 Empty Fields", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = {
                                    batchInputText = getBatchTemplate(selectedBatchType)
                                    batchValidationResult = null
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDark) DuoDarkSurface else DuoSoftGray,
                                    contentColor = if (isDark) Color.White else DuoSlate
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1.2f).height(36.dp),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("💡 Load Examples", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = {
                                    batchInputText = ""
                                    batchValidationResult = null
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDark) DuoDarkSurface else DuoSoftGray,
                                    contentColor = if (isDark) Color.White else DuoSlate
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(36.dp),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("🗑️ Clear", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // Batch Input Multi-line text field
                        OutlinedTextField(
                            value = batchInputText,
                            onValueChange = {
                                batchInputText = it
                                batchValidationResult = null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                                .testTag("batch_textarea_input"),
                            shape = RoundedCornerShape(12.dp),
                            textStyle = androidx.compose.ui.text.TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                                unfocusedTextColor = if (isDark) DuoDarkText else DuoSlate,
                                focusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray,
                                unfocusedContainerColor = if (isDark) DuoDarkSurface else DuoSoftGray,
                                focusedBorderColor = DuoBlue
                            )
                        )

                        // Bulk Validate & Preview Button
                        DuoButton(
                            onClick = {
                                if (batchInputText.trim().isEmpty()) {
                                    importStatusMessage = "⚠️ Your batch text area is completely empty!"
                                    return@DuoButton
                                }
                                batchValidationResult = validateBatch(
                                    rawText = batchInputText,
                                    activeType = selectedBatchType,
                                    existingList = viewModel.allVocabulary.value
                                )
                                importStatusMessage = null
                            },
                            backgroundColor = DuoBlue,
                            shadowColor = DuoBlueDark,
                            modifier = Modifier.fillMaxWidth().testTag("batch_validate_btn")
                        ) {
                            Icon(Icons.Default.CheckCircle, "Validate batch inputs", tint = Color.White)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("VALIDATE BATCH & PREVIEW", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                }
            }

            // Preview Section if batchValidationResult is available
            if (batchValidationResult != null) {
                val result = batchValidationResult!!

                // A. Show Status Report
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkSurface else DuoSoftGray),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("📊 BATCH INSPECTOR STATUS", fontWeight = FontWeight.Black, fontSize = 11.sp, color = DuoBlue)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Text("🟩 Valid: ${result.readyToImport.size} cards", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = DuoGreenDark)
                                if (result.duplicates.isNotEmpty()) {
                                    Text("🟧 Existing: ${result.duplicates.size} cards", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = DuoOrange)
                                }
                                if (result.broken.isNotEmpty()) {
                                    Text("🟥 Format Errors: ${result.broken.size} cards", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Red)
                                }
                            }
                        }
                    }
                }

                // B. Broken Blocks Warning
                if (result.broken.isNotEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else Color(0xFFFFECEF)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.5.dp, Color.Red, RoundedCornerShape(12.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Warning, "Broken blocks feedback", tint = Color.Red, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("REJECTED / MALFORMED BLOCKS (${result.broken.size})", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.Red)
                                }
                                Text(
                                    text = "The system will safely exclude these entries to prevent crashes. Please review spacing or field spellings:",
                                    fontSize = 11.sp,
                                    color = if (isDark) DuoDarkText else DuoSlate
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    result.broken.take(3).forEach { (blockMap, err) ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(if (isDark) DuoDarkSurface else DuoSoftGray.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                                .padding(6.dp)
                                        ) {
                                            Text(
                                                text = "• Error: $err\nParsed: ${blockMap.entries.take(4).joinToString(", ") { "${it.key}:${it.value}" }}...",
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = Color.Red
                                            )
                                        }
                                    }
                                    if (result.broken.size > 3) {
                                        Text("And ${result.broken.size - 3} more broken entries...", fontSize = 10.sp, color = DuoGray, fontStyle = FontStyle.Italic)
                                    }
                                }
                            }
                        }
                    }
                }

                // C. Duplicate warning
                if (result.duplicates.isNotEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else Color(0xFFFFF7ED)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.5.dp, DuoOrange, RoundedCornerShape(12.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Info, "duplicates found", tint = DuoOrange, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("EXISTING ENTRIES DETECTED (${result.duplicates.size})", fontWeight = FontWeight.Black, fontSize = 11.sp, color = DuoOrange)
                                }
                                Text(
                                    text = "${result.duplicates.size} words already exist in database. They will be skipped unless you choose 'Save anyway'. Samples: " + 
                                            result.duplicates.take(5).joinToString(", ") { "'${it.first.word}'" },
                                    fontSize = 11.sp,
                                    color = if (isDark) DuoDarkText else DuoSlate
                                )
                            }
                        }
                    }
                }

                // D. Live Valid Batch Cards Layout Preview
                if (result.readyToImport.isNotEmpty()) {
                    item {
                        Text(
                            text = "👀 LIVE VALID CARDS PREVIEW (${result.readyToImport.size}):",
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            color = DuoGreenDark,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }

                    // Loop valid cards in summary rows
                    result.readyToImport.forEach { entity ->
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(12.dp))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Left: German + Meanings
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = entity.word,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 15.sp,
                                                color = DuoGreenDark
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .background(DuoBlue.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                            ) {
                                                Text(entity.partOfSpeech, fontSize = 8.sp, fontWeight = FontWeight.Bold, color = DuoBlue)
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "EN: ${entity.englishMeaning} | BN: ${entity.banglaMeaning}",
                                            fontSize = 11.sp,
                                            color = DuoGray,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // Right: Level Badge
                                    Box(
                                        modifier = Modifier
                                            .background(DuoOrange, RoundedCornerShape(6.dp))
                                            .padding(horizontal = 6.dp, vertical = 3.dp)
                                    ) {
                                        Text(entity.cefrLevel, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }

                    // Save Buttons Footer
                    item {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 10.dp)
                        ) {
                            // Option 1: Import only new safe ones
                            DuoButton(
                                onClick = {
                                    viewModel.importVocabularies(result.readyToImport)
                                    isSuccessOverlayActive = true
                                    batchValidationResult = null
                                    batchInputText = getBatchTemplate(selectedBatchType)
                                    importStatusMessage = "✔️ Imported ${result.readyToImport.size} new valid cards successfully!"
                                },
                                backgroundColor = DuoGreen,
                                shadowColor = DuoGreenDark,
                                modifier = Modifier.fillMaxWidth().testTag("batch_save_new_btn")
                            ) {
                                Icon(Icons.Default.Cloud, "Import valid entries")
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("SAVE VALID CARDS (${result.readyToImport.size})", fontWeight = FontWeight.Black, fontSize = 13.sp)
                            }

                            // Option 2: Force save everything including duplicates
                            if (result.duplicates.isNotEmpty()) {
                                Button(
                                    onClick = {
                                        val totalList = result.readyToImport + result.duplicates.map { it.first }
                                        viewModel.importVocabularies(totalList)
                                        isSuccessOverlayActive = true
                                        batchValidationResult = null
                                        batchInputText = getBatchTemplate(selectedBatchType)
                                        importStatusMessage = "✔️ Hard saved ${totalList.size} batch items successfully!"
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = DuoOrange),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(44.dp).testTag("batch_save_all_btn")
                                ) {
                                    Icon(Icons.Default.Refresh, "Force save bulk update", tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("FORCE IMPORT ALL (${result.readyToImport.size + result.duplicates.size} CARDS)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                } else if (result.duplicates.isEmpty() && result.broken.isEmpty()) {
                    // Empty list output
                    item {
                        Text(
                            text = "❓ No valid entries extracted. Check format of input text.",
                            color = DuoGray,
                            fontSize = 12.sp,
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
        }

        // --- TAB 4: OCR SCAN CAMERA VIEWFINDER ---
        if (activeImportTab == "ocr") {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(24.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("📷 HIGH-FIDELITY ACTIVE OCR TRANSLATION SCANNER", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = DuoOrange)
                        
                        // Scanner glass/viewfinder box design with live lasers
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0F172A))
                                .border(1.5.dp, DuoOrange, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(12.dp),
                                verticalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Text("[OCR READOUT HEADS]", fontSize = 8.sp, color = DuoOrange, fontFamily = FontFamily.Monospace)
                                Text("Line 1: der Apfel schmeckt süß.", fontSize = 13.sp, color = Color.White.copy(alpha = 0.8f), fontFamily = FontFamily.Serif)
                                Text("Line 2: wir machen Deutschaufgaben.", fontSize = 13.sp, color = Color.White.copy(alpha = 0.8f), fontFamily = FontFamily.Serif)
                                Text("Line 3: laufen im kühlen grünen Park.", fontSize = 11.sp, color = DuoGray.copy(alpha = 0.5f), fontFamily = FontFamily.Monospace)
                            }

                            // Glowing scan line overlay
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .align(Alignment.TopCenter)
                                    .graphicsLayer(translationY = laserY * 160.dp.value)
                                    .background(DuoOrange)
                            )
                        }

                        // Scan Trigger Button
                        DuoButton(
                            onClick = {
                                isOcrScanning = true
                                coroutineScope.launch {
                                    delay(1200) // loader delay simulation
                                    
                                    // Simulated scanned parsed results
                                    ocrDetectedCards = listOf(
                                        VocabularyEntity(
                                            word = "der Apfel",
                                            englishMeaning = "apple",
                                            banglaMeaning = "আপেল",
                                            partOfSpeech = "Noun",
                                            cefrLevel = "A1",
                                            exampleSentence = "Der rote Apfel schmeckt süß.",
                                            exampleTranslation = "The red apple tastes sweet.",
                                            levelCode = 1,
                                            article = "der",
                                            pluralForm = "die Äpfel",
                                            topic = "Food"
                                        ),
                                        VocabularyEntity(
                                            word = "machen",
                                            englishMeaning = "to do / make",
                                            banglaMeaning = "করা / তৈরি করা",
                                            partOfSpeech = "Verb",
                                            cefrLevel = "A1",
                                            exampleSentence = "Wir machen unsere Deutschaufgaben.",
                                            exampleTranslation = "We are doing our German homework.",
                                            levelCode = 1,
                                            perfektForm = "hat gemacht",
                                            topic = "Daily Life"
                                        )
                                    )
                                    isOcrScanning = false
                                }
                            },
                            backgroundColor = DuoOrange,
                            shadowColor = DuoOrangeDark,
                            enabled = !isOcrScanning,
                            modifier = Modifier.fillMaxWidth().testTag("ocr_scan_btn")
                        ) {
                            if (isOcrScanning) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("DECONSTRUCTING SCAN PIXELS...", fontWeight = FontWeight.Black, fontSize = 12.sp)
                            } else {
                                Icon(Icons.Default.CameraAlt, "Camera Scan")
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("PROCESS PHOTO VIA OCR TEXT SCAN", fontWeight = FontWeight.Black, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            if (ocrDetectedCards.isNotEmpty()) {
                item {
                    Text("OCR EXTRACTED VERDICT CARDS:", fontWeight = FontWeight.Black, fontSize = 11.sp, color = DuoOrangeDark)
                }

                items(
                    items = ocrDetectedCards,
                    key = { it.id },
                    contentType = { "ocr_detected_card" }
                ) { card ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkCard else DuoSoftGray),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, DuoOrange.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(card.word, fontWeight = FontWeight.Black, fontSize = 16.sp, color = DuoOrange)
                            Text("English: ${card.englishMeaning}", fontSize = 12.sp, color = if (isDark) DuoDarkText else DuoSlate)
                            Text("Bangla: ${card.banglaMeaning}", fontSize = 11.sp, color = DuoGray)
                        }
                    }
                }

                item {
                    DuoButton(
                        onClick = {
                            initiateSaveOfEntities(ocrDetectedCards)
                        },
                        backgroundColor = DuoGreen,
                        shadowColor = DuoGreenDark,
                        modifier = Modifier.fillMaxWidth().testTag("ocr_save_all_btn")
                    ) {
                        Icon(Icons.Default.Save, "Save scanned")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("IMPORT DETECTED WORDS", fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }
                }
            }
        }

        // --- TAB 5: MIX IMPORT (THEMA BATCH) ---
        if (activeImportTab == "mix") {
            val executeSmartApply: () -> Unit = {
                val resolvedThemaName = mixThemaName.trim().ifEmpty {
                    mixValidationResult?.effectiveThemaName.orEmpty()
                }
                isApplyingSmartMix = true
                viewModel.applySmartMixBatch(
                    level = mixSelectedLevel,
                    themaName = resolvedThemaName,
                    items = mixSmartReviewItems,
                    targetExistingThemaId = mixTargetExistingThemaId
                ) { report ->
                    isApplyingSmartMix = false
                    if (report.failures.isNotEmpty() &&
                        report.addedNewCount + report.linkedExistingCount + report.movedCount + report.keptBothCount + report.deletedCount == 0
                    ) {
                        mixErrorMessage = "⚠️ ${report.failures.first()}"
                    } else {
                        val themaSummary = report.targetThema?.let {
                            "${it.cefrLevel} — Thema ${com.example.data.database.formatSerialNumber(it.themaNumber)} (${it.themaName})"
                        } ?: "existing vocabulary"
                        val failureSuffix = if (report.failures.isNotEmpty()) {
                            " | Warnings: ${report.failures.joinToString("; ")}"
                        } else ""
                        mixSuccessMessage =
                            "✓ Applied to $themaSummary: Added ${report.addedNewCount}, Linked ${report.linkedExistingCount}, Moved ${report.movedCount}, Both ${report.keptBothCount}, Deleted ${report.deletedCount}, Skipped ${report.skippedCount}.$failureSuffix"
                        mixValidationResult = null
                        mixSmartAnalysis = null
                        mixSmartReviewItems = emptyList()
                        mixErrorMessage = null
                        mixInputText = ""
                        mixTargetExistingThemaId = null
                        isSuccessOverlayActive = true
                    }
                }
            }

            mixImportSection(
                isDark = isDark,
                selectedLevel = mixSelectedLevel,
                onLevelChange = { newLevel ->
                    mixSelectedLevel = newLevel
                    mixTargetExistingThemaId = null
                    mixValidationResult = null
                    mixSmartAnalysis = null
                    mixSmartReviewItems = emptyList()
                    mixErrorMessage = null
                    mixSuccessMessage = null
                },
                themaName = mixThemaName,
                onThemaNameChange = { newName ->
                    mixThemaName = newName
                    mixValidationResult = null
                    mixSmartAnalysis = null
                    mixSmartReviewItems = emptyList()
                    mixErrorMessage = null
                    mixSuccessMessage = null
                },
                targetExistingThemaId = mixTargetExistingThemaId,
                onTargetExistingThemaChange = { existingId ->
                    mixTargetExistingThemaId = existingId
                    mixValidationResult = null
                    mixSmartAnalysis = null
                    mixSmartReviewItems = emptyList()
                    mixErrorMessage = null
                    mixSuccessMessage = null
                },
                mixInputText = mixInputText,
                onMixInputChange = { newText ->
                    mixInputText = newText
                    mixValidationResult = null
                    mixSmartAnalysis = null
                    mixSmartReviewItems = emptyList()
                    mixErrorMessage = null
                    mixSuccessMessage = null
                },
                validationResult = mixValidationResult,
                smartAnalysis = mixSmartAnalysis,
                smartReviewItems = mixSmartReviewItems,
                isApplyingSmartMix = isApplyingSmartMix,
                onToggleSmartCheckbox = { uid ->
                    mixSmartReviewItems = SmartDuplicateEngine.toggleItemCheckbox(mixSmartReviewItems, uid)
                },
                onChangeSmartAction = { uid, action ->
                    mixSmartReviewItems = SmartDuplicateEngine.setItemAction(mixSmartReviewItems, uid, action)
                },
                onSelectAllInBucket = { bucket ->
                    mixSmartReviewItems = SmartDuplicateEngine.selectAllInBucket(mixSmartReviewItems, bucket)
                },
                onDeselectAllInBucket = { bucket ->
                    mixSmartReviewItems = SmartDuplicateEngine.deselectAllInBucket(mixSmartReviewItems, bucket)
                },
                onConfirmSmartApply = {
                    val resolvedThemaName = mixThemaName.trim().ifEmpty {
                        mixValidationResult?.effectiveThemaName.orEmpty()
                    }
                    val summary = SmartDuplicateEngine.buildSummary(
                        items = mixSmartReviewItems,
                        targetThemaName = resolvedThemaName,
                        targetExistingThemaId = mixTargetExistingThemaId
                    )
                    if (summary.conflictError != null) {
                        mixErrorMessage = "⚠️ ${summary.conflictError}"
                    } else if (summary.deleteCount > 0) {
                        showSmartDeleteConfirmDialog = true
                    } else {
                        executeSmartApply()
                    }
                },
                onValidate = {
                    mixSuccessMessage = null
                    if (mixInputText.trim().isEmpty()) {
                        mixErrorMessage = "⚠️ Please paste mixed vocabulary records before validating."
                        mixValidationResult = null
                        mixSmartAnalysis = null
                        mixSmartReviewItems = emptyList()
                    } else {
                        val (parsed, analysis) = SmartDuplicateEngine.analyzeMixImport(
                            rawText = mixInputText,
                            selectedLevel = mixSelectedLevel,
                            enteredThemaName = mixThemaName,
                            existingVocab = allVocabList,
                            allThemas = allThemasList,
                            allLinks = allVocabThemaLinksList
                        )
                        if (mixThemaName.isBlank() && parsed.detectedThema.isNotBlank()) {
                            mixThemaName = parsed.detectedThema
                        }
                        if (parsed.effectiveThemaName.isBlank()) {
                            mixErrorMessage = "⚠️ Please enter a Thema name (or include a 'Thema: ...' header in your paste)."
                            mixValidationResult = null
                            mixSmartAnalysis = null
                            mixSmartReviewItems = emptyList()
                        } else if (parsed.totalRecords == 0) {
                            mixErrorMessage = "⚠️ No vocabulary records found in the pasted block."
                            mixValidationResult = null
                            mixSmartAnalysis = null
                            mixSmartReviewItems = emptyList()
                        } else {
                            mixErrorMessage = null
                            mixValidationResult = parsed
                            mixSmartAnalysis = analysis
                            mixSmartReviewItems = analysis.items
                        }
                    }
                },
                onSaveValid = { validEntities ->
                    val resolvedThemaName = mixThemaName.trim().ifEmpty {
                        mixValidationResult?.effectiveThemaName.orEmpty()
                    }
                    if (resolvedThemaName.isBlank()) {
                        mixErrorMessage = "⚠️ Thema name is required before saving."
                    } else {
                        viewModel.saveMixImportBatch(
                            level = mixSelectedLevel,
                            themaName = resolvedThemaName,
                            vocabs = validEntities,
                            targetExistingThemaId = mixTargetExistingThemaId
                        ) { savedThema ->
                            val paddedNum = com.example.data.database.formatSerialNumber(savedThema.themaNumber)
                            mixSuccessMessage = "✓ Saved ${validEntities.size} words to ${savedThema.cefrLevel} — Thema $paddedNum (${savedThema.themaName})."
                            mixValidationResult = null
                            mixSmartAnalysis = null
                            mixSmartReviewItems = emptyList()
                            mixErrorMessage = null
                            mixInputText = ""
                            mixTargetExistingThemaId = null
                            isSuccessOverlayActive = true
                        }
                    }
                },
                allThemas = allThemasList,
                allVocab = allVocabList,
                allVocabThemaLinks = allVocabThemaLinksList,
                mixErrorMessage = mixErrorMessage,
                mixSuccessMessage = mixSuccessMessage
            )
        }

        // --- COMMON LOG DISPLAY FEEDBACK SECTION ---
        if (importStatusMessage != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDark) DuoDarkCard else DuoGreenLight.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = if (importStatusMessage!!.startsWith("⚠️") || importStatusMessage!!.startsWith("❌")) DuoOrange else DuoGreen,
                            shape = RoundedCornerShape(12.dp)
                        )
                ) {
                    Text(
                        text = importStatusMessage!!,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = if (isDark) DuoDarkText else DuoSlate,
                        modifier = Modifier.padding(14.dp),
                        lineHeight = 16.sp
                    )
                }
            }
        }

        // Parse list result visuals
        if (parsedCardsResult.isNotEmpty()) {
            item {
                Text(
                    text = "STRUCTURED PAYLOAD JSON SCRIPT:",
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp,
                    color = DuoBlueDark,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }

            item {
                JsonTextView(json = generatedJsonResult, isDark = isDark)
            }
        }
    }

    // --- SUCCESS ALERTIMPORT TRIGGER POPUP OVERLAY ---
    if (isSuccessOverlayActive) {
        AlertDialog(
            onDismissRequest = { isSuccessOverlayActive = false },
            confirmButton = {
                DuoButton(
                    onClick = { isSuccessOverlayActive = false },
                    backgroundColor = DuoGreen,
                    shadowColor = DuoGreenDark,
                    modifier = Modifier.width(130.dp)
                ) {
                    Text("OK", fontWeight = FontWeight.Black, fontSize = 14.sp)
                }
            },
            icon = { Text("☁️", fontSize = 34.sp) },
            title = {
                Text(
                    text = "Sync Successful!",
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = if (isDark) Color.White else DuoSlate
                )
            },
            text = {
                Text(
                    text = "Synchronized parsed cards with cloud databases. Everything is fully integrated and saved in local cache!",
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                    color = if (isDark) DuoDarkText.copy(alpha = 0.8f) else DuoSlate
                )
            },
            shape = RoundedCornerShape(24.dp),
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray,
            modifier = Modifier.dialogFadeScale().testTag("import_success_dialog")
        )
    }

    // --- 🚨 DUPLICATE DETECTED MULTI-CHOICE ALERT POPUP ---
    if (duplicateAlertToShow != null) {
        val existing = duplicateAlertToShow!!
        val cardAttempted = activeCardToSave!!

        AlertDialog(
            onDismissRequest = {
                // Treated as cancel / skip
                duplicateAlertToShow = null
                activeCardToSave = null
                currentDuplicateCheckIndex++
                processNextInSaveList()
            },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("⚠️ ", fontSize = 22.sp)
                    Text(
                        text = "Vocabulary already exists",
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp,
                        color = if (isDark) Color.White else DuoSlate
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "The word you are trying to save/import matches an existing item. Details of existing card:",
                        fontSize = 12.sp,
                        color = if (isDark) DuoDarkText.copy(alpha = 0.8f) else DuoGray,
                        lineHeight = 16.sp
                    )

                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkSurface else DuoSoftGray),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = existing.word,
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp,
                                color = DuoGreenDark
                            )
                            Divider(color = if (isDark) DuoDarkBorder else DuoLightGray, modifier = Modifier.padding(vertical = 4.dp))
                            
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "Level: ${existing.cefrLevel}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = DuoOrange
                                )
                                Text(
                                    text = "Type: ${existing.partOfSpeech}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = DuoBlue
                                )
                            }
                            Text(
                                text = "Topic: ${existing.topic}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isDark) DuoDarkText else DuoSlate
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Open Existing
                        Button(
                            onClick = {
                                viewModel.managerSearchQuery.value = existing.word
                                viewModel.setScreen("add_vocab")

                                duplicateAlertToShow = null
                                activeCardToSave = null
                                pendingSaveList = emptyList()
                                currentDuplicateCheckIndex = -1
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DuoBlue),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(40.dp).testTag("dialog_open_existing")
                        ) {
                            Text("Open Existing", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = Color.White)
                        }

                        // Edit Existing
                        Button(
                            onClick = {
                                viewModel.managerSearchQuery.value = existing.word
                                viewModel.editingVocabFromDuplicate.value = existing
                                viewModel.setScreen("add_vocab")

                                duplicateAlertToShow = null
                                activeCardToSave = null
                                pendingSaveList = emptyList()
                                currentDuplicateCheckIndex = -1
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DuoOrange),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(40.dp).testTag("dialog_edit_existing")
                        ) {
                            Text("Edit Existing", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = Color.White)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Save Anyway
                        Button(
                            onClick = {
                                viewModel.importVocabularies(listOf(cardAttempted))
                                duplicateAlertToShow = null
                                activeCardToSave = null
                                currentDuplicateCheckIndex++
                                processNextInSaveList()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DuoGreen),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(40.dp).testTag("dialog_save_anyway")
                        ) {
                            Text("Save Anyway", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = Color.White)
                        }

                        // Cancel
                        Button(
                            onClick = {
                                duplicateAlertToShow = null
                                activeCardToSave = null
                                currentDuplicateCheckIndex++
                                processNextInSaveList()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (isDark) DuoDarkSurface else DuoLightGray),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(40.dp).testTag("dialog_cancel")
                        ) {
                            Text("Cancel", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = if (isDark) Color.White else DuoSlate)
                        }
                    }
                }
            },
            shape = RoundedCornerShape(24.dp),
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray,
            modifier = Modifier.dialogFadeScale().testTag("duplicate_warning_dialog")
        )
    }

    // --- 🗑️ EXPLICIT SMART DUPLICATE DELETION CONFIRMATION DIALOG ---
    if (showSmartDeleteConfirmDialog) {
        val queuedDeletes = mixSmartReviewItems.filter { it.action == SmartWordAction.DELETE_EXISTING }
        val resolvedThemaName = mixThemaName.trim().ifEmpty {
            mixValidationResult?.effectiveThemaName.orEmpty()
        }
        AlertDialog(
            onDismissRequest = { showSmartDeleteConfirmDialog = false },
            icon = {
                Icon(Icons.Default.DeleteForever, contentDescription = "Delete confirmation", tint = DuoRed)
            },
            title = {
                Text(
                    text = "Confirm Deletion (${queuedDeletes.size} word(s))",
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = DuoRed
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Deleting removes each listed word from main vocabulary, Learned Vocabulary, and ALL Thema associations permanently.",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) DuoDarkText else DuoSlate
                    )
                    queuedDeletes.forEach { delItem ->
                        val ex = delItem.matchedExisting
                        val themaSummary = if (delItem.currentThemas.isEmpty()) {
                            "Not Assigned to Any Thema"
                        } else {
                            delItem.currentThemas.joinToString(", ") { it.displayLabel }
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (isDark) DuoDarkSurface else Color.White),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, DuoRed.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                .testTag("smart_delete_item_${ex?.word ?: delItem.parsedEntity.word}")
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = ex?.word ?: delItem.parsedEntity.word,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp,
                                    color = DuoRed
                                )
                                Text(
                                    text = "Type: ${ex?.partOfSpeech ?: delItem.parsedEntity.partOfSpeech} • Level: ${ex?.cefrLevel ?: delItem.parsedEntity.cefrLevel}",
                                    fontSize = 11.sp,
                                    color = if (isDark) DuoDarkText else DuoSlate
                                )
                                Text(
                                    text = "Thema(s): $themaSummary",
                                    fontSize = 11.sp,
                                    color = DuoGray
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                DuoButton(
                    onClick = {
                        showSmartDeleteConfirmDialog = false
                        isApplyingSmartMix = true
                        viewModel.applySmartMixBatch(
                            level = mixSelectedLevel,
                            themaName = resolvedThemaName,
                            items = mixSmartReviewItems,
                            targetExistingThemaId = mixTargetExistingThemaId
                        ) { report ->
                            isApplyingSmartMix = false
                            val themaSummary = report.targetThema?.let {
                                "${it.cefrLevel} — Thema ${com.example.data.database.formatSerialNumber(it.themaNumber)} (${it.themaName})"
                            } ?: "existing vocabulary"
                            mixSuccessMessage =
                                "✓ Applied to $themaSummary: Added ${report.addedNewCount}, Linked ${report.linkedExistingCount}, Moved ${report.movedCount}, Both ${report.keptBothCount}, Deleted ${report.deletedCount}, Skipped ${report.skippedCount}."
                            mixValidationResult = null
                            mixSmartAnalysis = null
                            mixSmartReviewItems = emptyList()
                            mixErrorMessage = null
                            mixInputText = ""
                            mixTargetExistingThemaId = null
                            isSuccessOverlayActive = true
                        }
                    },
                    backgroundColor = DuoRed,
                    shadowColor = DuoRedDark,
                    modifier = Modifier.testTag("smart_delete_confirm_btn")
                ) {
                    Text("DELETE & APPLY", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSmartDeleteConfirmDialog = false },
                    modifier = Modifier.testTag("smart_delete_cancel_btn")
                ) {
                    Text("Cancel", fontWeight = FontWeight.Bold)
                }
            },
            shape = RoundedCornerShape(24.dp),
            containerColor = if (isDark) DuoDarkCard else DuoSoftGray,
            modifier = Modifier.testTag("smart_delete_confirm_dialog")
        )
    }
}

// Convert multiline text to ParsedVocab segments
fun parseInputText(text: String): List<ParsedVocab> {
    val lines = text.split("\n")
    val cards = mutableListOf<ParsedVocab>()
    var currentCard = mutableMapOf<String, String>()

    for (rawLine in lines) {
        val line = rawLine.trim()
        if (line.isEmpty()) continue

        val colonIndex = line.indexOf(':')
        if (colonIndex == -1) continue

        val key = line.substring(0, colonIndex).trim().uppercase()
        val value = line.substring(colonIndex + 1).trim()

        if (key == "WORD" || key == "LEVEL") {
            if (currentCard.containsKey("WORD")) {
                cards.add(mapToParsedVocab(currentCard))
                currentCard = mutableMapOf()
            }
        }
        currentCard[key] = value
    }

    if (currentCard.containsKey("WORD")) {
        cards.add(mapToParsedVocab(currentCard))
    }

    return cards
}

// Convert parsed card models back to pretty JSON presentation string
fun convertListToJson(list: List<ParsedVocab>): String {
    val sb = StringBuilder()
    sb.append("[\n")
    list.forEachIndexed { index, item ->
        sb.append("  {\n")
        sb.append("    \"LEVEL\": \"${item.level}\",\n")
        sb.append("    \"TYPE\": \"${item.type}\",\n")
        sb.append("    \"WORD\": \"${item.word}\",\n")
        sb.append("    \"PLURAL_OR_PERFEKT\": \"${item.pluralOrPerfekt}\",\n")
        sb.append("    \"ENGLISH\": \"${item.english}\",\n")
        sb.append("    \"BANGLA\": \"${item.bangla}\",\n")
        sb.append("    \"EXAMPLE\": \"${item.example}\",\n")
        sb.append("    \"TOPIC\": \"${item.topic}\"\n")
        sb.append("  }")
        if (index < list.size - 1) {
            sb.append(",")
        }
        sb.append("\n")
    }
    sb.append("]")
    return sb.toString()
}

fun mapToParsedVocab(map: Map<String, String>): ParsedVocab {
    return ParsedVocab(
        level = map["LEVEL"] ?: "A1",
        type = map["TYPE"] ?: "Noun",
        word = map["WORD"] ?: "",
        pluralOrPerfekt = map["PLURAL"] ?: map["PERFEKT"] ?: map["PLURAL_OR_PERFEKT"] ?: "",
        english = map["ENGLISH"] ?: "",
        bangla = map["BANGLA"] ?: "",
        example = map["EXAMPLE"] ?: "",
        topic = map["TOPIC"] ?: "General"
    )
}

@Composable
fun JsonTextView(json: String, isDark: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isDark) DuoDarkSurface else DuoSoftGray, RoundedCornerShape(12.dp))
            .border(1.dp, if (isDark) DuoDarkBorder else DuoLightGray, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Text(
            text = json,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            color = if (isDark) DuoDarkText else DuoSlate,
            lineHeight = 14.sp
        )
    }
}
