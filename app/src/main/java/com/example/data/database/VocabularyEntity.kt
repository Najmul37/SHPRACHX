package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass

@Entity(tableName = "vocabulary")
@JsonClass(generateAdapter = true)
data class VocabularyEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val word: String,
    val englishMeaning: String,
    val banglaMeaning: String,
    val partOfSpeech: String, // Noun, Verb, Adjective, Other
    val cefrLevel: String, // A1, A2, B1, B2, C1
    val exampleSentence: String,
    val exampleTranslation: String,
    val exampleTranslationBangla: String = "",
    val isLearned: Boolean = false,
    val lastLearnedTimestamp: Long = 0L,
    val nextReviewTimestamp: Long = 0L,
    val difficultyRating: String = "", // "easy", "medium", "hard"
    val levelCode: Int = 1, // 1 for A1, 2 for A2, etc.
    val article: String = "",
    val pluralForm: String = "",
    val perfektForm: String = "",
    val topic: String = "General",
    val isConfused: Boolean = false,
    val easyStreak: Int = 0,
    val isArchived: Boolean = false,
    val praeteritumForm: String = "",
    val comparativeForm: String = "",
    val superlativeForm: String = "",
    val grammarForm: String = "",
    val isImported: Boolean = false,
    val isDeleted: Boolean = false,
    val validationError: String = "",
    val learnedSequence: Long = 0L,
    
    // safe optional SRS fields
    val memoryStrength: Double? = 0.0,
    val srsState: String? = "learning",
    val nextReview: Long? = null,
    val reviewHistory: String? = "",
    val lastReviewedAt: Long? = null,
    val intervalDays: Int? = 1,

    // Optional Mix Import / Thema metadata
    val pluralPattern: String = "",
    val themaId: String = "",
    val themaName: String = "",
    val themaNumber: Int = 0
)

fun normalizeGermanWord(word: String): String {
    val trimmed = word.trim()
    val lower = trimmed.lowercase()
    return when {
        lower.startsWith("der ") -> trimmed.substring(4).trim()
        lower.startsWith("die ") -> trimmed.substring(4).trim()
        lower.startsWith("das ") -> trimmed.substring(4).trim()
        else -> trimmed
    }
}

fun normalizeForDuplicateCheck(word: String): String {
    var text = word.lowercase().trim()
    text = text.replace("\\s+".toRegex(), " ")
    if (text.startsWith("der ") || text.startsWith("die ") || text.startsWith("das ")) {
        text = text.substring(4).trim()
    }
    text = text.replace("\\s+".toRegex(), " ")
    return text
}

fun detectTopic(word: String, english: String, bangla: String): String {
    val w = word.lowercase()
    val e = english.lowercase()
    val b = bangla.lowercase()

    // 1. Food keywords
    val foodKeywordsWord = listOf("apfel", "essen", "trinken", "milch", "wasser", "saft", "brot", "gemüse", "obst", "fleisch", "reis", "küche", "kochen", "mahlzeit", "abendessen", "mittagessen", "frühstück", "zucker", "salz", "restaurant", "käse", "kartoffel", "zwiebel", "knoblauch", "banane", "orange", "weintraube", "fisch", "hühnchen", "rindfleisch", "bäckerei", "hungrig", "durstig")
    val foodKeywordsEng = listOf("apple", "food", "eat", "drink", "milk", "water", "juice", "bread", "fruit", "vegetable", "meat", "rice", "kitchen", "cook", "meal", "dinner", "lunch", "breakfast", "sugar", "salt", "restaurant", "cheese", "potato", "onion", "garlic", "banana", "orange", "grape", "fish", "chicken", "beef", "bakery", "hungry", "thirsty")
    val foodKeywordsBng = listOf("আপেল", "খাবার", "খাওয়া", "পান করা", "দুধ", "জল", "পানি", "জুস", "রুটি", "ফল", "সবজি", "মাংস", "ভাত", "রান্না", "ভোজন", "রাতের খাবার", "দুপুরের খাবার", "সকালের খাবার", "চিনি", "লবণ", "রেস্তোরাঁ")

    if (foodKeywordsWord.any { w.contains(it) } || foodKeywordsEng.any { e.contains(it) } || foodKeywordsBng.any { b.contains(it) }) {
        return "Food"
    }

    // 2. Health keywords
    val healthKeywordsWord = listOf("gesundheit", "arzt", "medizin", "tablette", "krank", "krankenhaus", "schmerz", "krankheit", "arztpraxis", "behandlung", "fieber", "husten", "grippe", "kopfschmerzen", "zahnschmerzen", "termin", "apotheke", "pflaster")
    val healthKeywordsEng = listOf("health", "doctor", "medicine", "pill", "sick", "hospital", "pain", "disease", "ill", "nurse", "clinic", "cure", "treatment", "fever", "cough", "flu", "sneeze", "headache", "toothache", "appointment", "pharmacy", "plaster", "bandaid")
    val healthKeywordsBng = listOf("স্বাস্থ্য", "ডাক্তার", "ঔষধ", "ট্যাবলেট", "অসুস্থ", "হাসপাতাল", "ব্যথা", "রোগ", "নার্স", "ক্লিনিক", "চিকিৎসা", "জ্বর", "কাশি", "মাথাব্যথা")

    if (healthKeywordsWord.any { w.contains(it) } || healthKeywordsEng.any { e.contains(it) } || healthKeywordsBng.any { b.contains(it) }) {
        return "Health"
    }

    // 3. Travel keywords
    val travelKeywordsWord = listOf("reise", "ausflug", "ticket", "fahrkarte", "zug", "bus", "flugzeug", "flug", "auto", "hotel", "bahnhof", "flughafen", "fliegen", "fahren", "gepäck", "reisepass", "karte", "ziel", "besuchen", "ankommen", "abfahren", "urlaub", "strand", "meer", "berge")
    val travelKeywordsEng = listOf("travel", "trip", "journey", "ticket", "train", "bus", "plane", "flight", "car", "hotel", "station", "airport", "fly", "drive", "ride", "baggage", "luggage", "passport", "map", "destination", "visit", "arrive", "depart", "vacation", "beach", "sea", "mountain")
    val travelKeywordsBng = listOf("ভ্রমণ", "যাত্রা", "টিকেট", "ট্রেন", "বাস", "বিমান", "ফ্লাইট", "গাড়ি", "গরি", "হোটেল", "স্টেশন", "বিমানবন্দর", "উড়ান", "পাসপোর্ট", "মানচিত্র", "গন্তব্য")

    if (travelKeywordsWord.any { w.contains(it) } || travelKeywordsEng.any { e.contains(it) } || travelKeywordsBng.any { b.contains(it) }) {
        return "Travel"
    }

    // 4. Education keywords
    val eduKeywordsWord = listOf("bildung", "schule", "universität", "buch", "lernen", "studieren", "student", "lehrer", "klasse", "unterricht", "hausaufgabe", "prüfung", "test", "kurs", "fach", "stift", "bleistift", "notizbuch", "lesen", "schreiben", "wissen", "vokabel", "bibliothek", "seite")
    val eduKeywordsEng = listOf("education", "school", "university", "book", "learn", "study", "student", "teacher", "class", "lesson", "homework", "exam", "test", "course", "subject", "pen", "pencil", "notebook", "read", "write", "knowledge", "vocabulary", "library", "page")
    val eduKeywordsBng = listOf("শিক্ষা", "বিদ্যালয়", "স্কুল", "বিশ্ববিদ্যালয়", "বই", "শেখা", "শিক্ষা দেওয়া", "ছাত্র", "শিক্ষক", "ক্লাস", "পরীক্ষা", "পাঠ", "হোমワーク", "হোমওয়ার্ক", "কলম", "পেন্সিল", "খাতা", "পড়া", "লেখা", "শব্দভাণ্ডার", "লাইব্রেরি")

    if (eduKeywordsWord.any { w.contains(it) } || eduKeywordsEng.any { e.contains(it) } || eduKeywordsBng.any { b.contains(it) }) {
        return "Education"
    }

    // 5. Daily Life keywords
    val dailyKeywordsWord = listOf("tägliche", "leben", "zuhause", "haus", "zimmer", "bett", "schlafen", "aufwachen", "arbeiten", "arbeit", "beruf", "freund", "familie", "putzen", "waschen", "duschen", "bad", "tag", "woche", "monat", "jahr", "zeit", "uhr", "morgen", "abend", "nacht", "heute", "gestern", "morgen", "menschen", "mann", "frau", "kind", "geld", "kaufen", "verkaufen", "geschäft", "kleidung", "vater", "mutter", "bruder", "schwester", "eltern")
    val dailyKeywordsEng = listOf("daily", "life", "home", "house", "room", "bed", "sleep", "wake", "work", "job", "friend", "family", "clean", "wash", "shadow", "shower", "bath", "day", "week", "month", "year", "time", "clock", "morning", "evening", "night", "today", "yesterday", "tomorrow", "people", "man", "woman", "child", "money", "buy", "sell", "shop", "clothes", "father", "mother", "brother", "sister", "parents")
    val dailyKeywordsBng = listOf("দৈনন্দিন", "জীবন", "বাড়ি", "ঘর", "বিছানা", "ঘুমানো", "জেগে ওঠা", "কাজ", "বন্ধু", "পরিবার", "পরিষ্কার", "ধোয়া", "গোসল", "দিন", "সপ্তাহ", "মাস", "বছর", "সময়", "ঘড়ি", "সকাল", "সন্ধ্যা", "রাত", "আজ", "গতকাল", "আগামীকাল", "মানুষ", "বাবা", "মা", "ভাই", "বোন", "পিতা", "মাতা")

    if (dailyKeywordsWord.any { w.contains(it) } || dailyKeywordsEng.any { e.contains(it) } || dailyKeywordsBng.any { b.contains(it) }) {
        return "Daily Life"
    }

    return "General"
}

data class RelatedWordsData(
    val synonyms: List<String> = emptyList(),
    val relatedVerbs: List<String> = emptyList(),
    val relatedNouns: List<String> = emptyList()
)

fun getRelatedWordsFor(vocab: VocabularyEntity, allWords: List<VocabularyEntity>): RelatedWordsData {
    val norm = vocab.word.trim().lowercase()
    val baseMap = mapOf(
        "machen" to RelatedWordsData(
            synonyms = listOf("tun", "vorbereiten", "erstellen"),
            relatedVerbs = listOf("arbeiten", "erledigen"),
            relatedNouns = listOf("die Arbeit", "die Aufgabe")
        ),
        "gehen" to RelatedWordsData(
            synonyms = listOf("laufen", "schreiten", "wandern"),
            relatedVerbs = listOf("reisen", "fahren"),
            relatedNouns = listOf("der Weg", "der Spaziergang")
        ),
        "sehen" to RelatedWordsData(
            synonyms = listOf("schauen", "blicken", "betrachten"),
            relatedVerbs = listOf("beobachten", "erkennen"),
            relatedNouns = listOf("das Bild", "das Auge")
        ),
        "sprechen" to RelatedWordsData(
            synonyms = listOf("reden", "sagen", "plaudern"),
            relatedVerbs = listOf("diskutieren", "antworten"),
            relatedNouns = listOf("die Sprache", "das Gespräch")
        ),
        "essen" to RelatedWordsData(
            synonyms = listOf("speisen", "verzehren", "futtern"),
            relatedVerbs = listOf("trinken", "kochen"),
            relatedNouns = listOf("das Essen", "die Mahlzeit", "der Apfel")
        ),
        "trinken" to RelatedWordsData(
            synonyms = listOf("bechern", "schlürfen"),
            relatedVerbs = listOf("essen", "schlucken"),
            relatedNouns = listOf("das Getränk", "das Wasser")
        ),
        "lernen" to RelatedWordsData(
            synonyms = listOf("studieren", "einprägen"),
            relatedVerbs = listOf("lehren", "üben"),
            relatedNouns = listOf("die Schule", "das Buch", "die Vokabel")
        ),
        "arbeiten" to RelatedWordsData(
            synonyms = listOf("schaffen", "tätig sein"),
            relatedVerbs = listOf("machen", "erledigen"),
            relatedNouns = listOf("die Arbeit", "der Beruf")
        )
    )

    val matched = baseMap[norm] ?: baseMap[normalizeGermanWord(vocab.word).lowercase()]
    if (matched != null) return matched

    // Fallback: dynamic query from local DB based on same topic & excluding self
    val sameTopicWords = allWords.filter { 
        it.topic.equals(vocab.topic, ignoreCase = true) && 
        it.word.trim().lowercase() != norm
    }
    
    val synonyms = sameTopicWords.take(2).map { it.word }
    val relatedVerbs = sameTopicWords.filter { it.partOfSpeech.equals("Verb", ignoreCase = true) }.take(2).map { it.word }
    val relatedNouns = sameTopicWords.filter { it.partOfSpeech.equals("Noun", ignoreCase = true) }.take(2).map { it.word }

    return RelatedWordsData(
        synonyms = synonyms,
        relatedVerbs = relatedVerbs,
        relatedNouns = relatedNouns
    )
}

fun getVerbType(word: String, perfektForm: String): String {
    val w = word.trim().lowercase()
    val p = perfektForm.trim().lowercase()
    
    // Known strong/irregular verbs or stem-changing in common lists
    val irregularVerbs = setOf(
        "gehen", "sehen", "sprechen", "essen", "trinken", "lesen", "schreiben",
        "nehmen", "geben", "kommen", "fahren", "laufen", "fliegen",
        "schlafen", "singen", "tragen", "helfen", "wissen", "denken", "bringen",
        "stehen", "verstehen", "liegen", "sitzen", "treffen", "finden", "tun",
        "haben", "sein", "werden", "können", "müssen", "sollen", "wollen", "dürfen", "mögen",
        "bleiben", "heissen", "heißen", "rufen", "schliessen", "schließen", "verlieren", "ziehen",
        "gewinnen", "schwimmen", "bitten", "lassen", "reiten", "scheinen", "schneiden",
        "einladen", "mitnehmen", "anrufen", "aufstehen", "fernsehen", "mitkommen"
    )
    
    if (irregularVerbs.contains(w)) return "Irregular Verb"
    
    // Rule-based check: strong verbs' Perfekt ends with "en" (e.g., geholfen, geschlossen, gefahren, gegangen)
    if (p.endsWith("en") && p.contains("ge")) return "Irregular Verb"
    
    // Modal verbs or auxiliary verbs are irregular/strong
    if (w in setOf("haben", "sein", "werden", "dürfen", "können", "mögen", "müssen", "sollen", "wollen")) return "Irregular Verb"
    
    return "Regular Verb"
}

fun getAdjectiveForms(word: String): Triple<String, String, String> {
    val w = word.trim().lowercase()
    
    // Map of irregular/special comparison forms
    val specials = mapOf(
        "gut" to Triple("gut", "besser", "am besten"),
        "viel" to Triple("viel", "mehr", "am meisten"),
        "gern" to Triple("gern", "lieber", "am liebsten"),
        "hoch" to Triple("hoch", "höher", "am höchsten"),
        "groß" to Triple("groß", "größer", "am größten"),
        "gros" to Triple("groß", "größer", "am größten"),
        "nah" to Triple("nah", "näher", "am nächsten"),
        "jung" to Triple("jung", "jünger", "am jüngsten"),
        "alt" to Triple("alt", "älter", "am ältesten"),
        "kalt" to Triple("kalt", "kälter", "am kältesten"),
        "warm" to Triple("warm", "wärmer", "am wärmsten"),
        "hart" to Triple("hart", "härter", "am härtesten"),
        "schwach" to Triple("schwach", "schwächer", "am schwächsten"),
        "stark" to Triple("stark", "stärker", "am stärksten"),
        "klug" to Triple("klug", "klüger", "am klügsten"),
        "dumm" to Triple("dumm", "dümmer", "am dümmsten"),
        "kurz" to Triple("kurz", "kürzer", "am kürzesten"),
        "lang" to Triple("lang", "länger", "am längsten"),
        "arm" to Triple("arm", "ärmer", "am ärmsten"),
        "gesund" to Triple("gesund", "gesünder", "am gesündesten")
    )
    
    val matched = specials[w]
    if (matched != null) {
        val isCapitalized = word.isNotEmpty() && word[0].isUpperCase()
        return if (isCapitalized) {
            Triple(matched.first.replaceFirstChar { it.uppercase() }, matched.second.replaceFirstChar { it.uppercase() }, matched.third)
        } else {
            matched
        }
    }
    
    // Fallback rule-based
    val base = word.trim()
    val comp = if (base.endsWith("el")) {
        base.substring(0, base.length - 2) + "ler"
    } else if (base.endsWith("er") && base.length > 3) {
        base.substring(0, base.length - 2) + "rer"
    } else {
        base + "er"
    }
    
    val superSuffix = if (base.endsWith("d") || base.endsWith("t") || base.endsWith("s") || base.endsWith("ß") || base.endsWith("z") || base.endsWith("x")) {
        "esten"
    } else {
        "sten"
    }
    val sup = "am " + base + superSuffix
    return Triple(base, comp, sup)
}

fun formatSerialNumber(oneBasedIndex: Int): String {
    return oneBasedIndex.coerceAtLeast(1).toString().padStart(2, '0')
}

fun buildArchivedCategorySets(
    allVocab: List<VocabularyEntity>,
    level: String,
    category: String
): List<List<VocabularyEntity>> {
    val archived = allVocab.filter { it.isArchived && !it.isDeleted }
    val levelWords = if (level.equals("ALL", ignoreCase = true)) {
        archived
    } else {
        archived.filter { it.cefrLevel.equals(level, ignoreCase = true) }
    }.sortedWith(
        compareBy<VocabularyEntity> { it.learnedSequence }
            .thenBy { it.id }
    )

    val categoryWords = when {
        category.equals("Noun", ignoreCase = true) ->
            levelWords.filter { it.partOfSpeech.equals("Noun", ignoreCase = true) }
        category.equals("Verb", ignoreCase = true) ->
            levelWords.filter { it.partOfSpeech.equals("Verb", ignoreCase = true) }
        category.equals("Adjective", ignoreCase = true) ->
            levelWords.filter { it.partOfSpeech.equals("Adjective", ignoreCase = true) }
        else -> levelWords.filter {
            !it.partOfSpeech.equals("Noun", ignoreCase = true) &&
            !it.partOfSpeech.equals("Verb", ignoreCase = true) &&
            !it.partOfSpeech.equals("Adjective", ignoreCase = true)
        }
    }

    return categoryWords.chunked(100)
}

fun resolveCustomPracticeRange(
    allVocab: List<VocabularyEntity>,
    level: String,
    category: String,
    setNumber: Int,
    rangeText: String
): List<VocabularyEntity> {
    val sets = buildArchivedCategorySets(allVocab, level, category)
    val setWords = sets.getOrNull(setNumber - 1) ?: return emptyList()

    val trimmed = rangeText.trim()
    if (trimmed.isEmpty() || trimmed.equals("ALL", ignoreCase = true)) {
        return setWords.toList()
    }

    val parts = trimmed.split("-")
    if (parts.size != 2) {
        return emptyList()
    }

    val start = parts[0].trim().toIntOrNull() ?: return emptyList()
    val end = parts[1].trim().toIntOrNull() ?: return emptyList()
    if (start < 1 || start > end || start > setWords.size) {
        return emptyList()
    }

    val fromIndex = start - 1
    val toIndex = end.coerceAtMost(setWords.size)
    return setWords.subList(fromIndex, toIndex).toList()
}


