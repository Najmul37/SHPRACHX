package com.example.view

import com.example.data.database.VocabularyEntity

data class GrammarNote(
    val prep: String,
    val case: String // "Akk" or "Dat"
)

data class VerbInfo(
    val infinitive: String,
    val praeteritum: String,
    val perfekt: String,
    val verbTypes: List<String>, // e.g. ["Regular Verb", "Trennbar", "Reflexive Verb"]
    val englishMeaning: String,
    val banglaMeaning: String,
    val grammarNotes: List<GrammarNote>,
    val exampleSentence: String,
    val exampleTranslation: String
)

object VerbHelper {

    private val praeteritumMap = mapOf(
        "lernen" to "lernte",
        "gehen" to "ging",
        "trinken" to "trank",
        "verstehen" to "verstand",
        "reisen" to "reiste",
        "entscheiden" to "entschied",
        "empfehlen" to "empfahl",
        "entwickeln" to "entwickelte",
        "vermeiden" to "vermied",
        "beeinflussen" to "beeinflusste",
        "unterstützen" to "unterstützte",
        "gewährleisten" to "gewährleistete",
        "kochen" to "kochte",
        "buchen" to "buchte",
        "fühlen" to "fühlte",
        "sprechen" to "sprach",
        "sehen" to "sah",
        "essen" to "aß",
        "schreiben" to "schrieb",
        "lesen" to "las",
        "nehmen" to "nahm",
        "geben" to "gab",
        "kommen" to "kam",
        "fahren" to "fuhr",
        "laufen" to "lief",
        "fliegen" to "flog",
        "schlafen" to "schlief",
        "singen" to "sang",
        "tragen" to "trug",
        "helfen" to "half",
        "wissen" to "wusste",
        "denken" to "dachte",
        "bringen" to "brachte",
        "stehen" to "stand",
        "liegen" to "lag",
        "sitzen" to "saß",
        "treffen" to "traf",
        "finden" to "fand",
        "tun" to "tat",
        "haben" to "hatte",
        "sein" to "war",
        "werden" to "wurde",
        "können" to "konnte",
        "müssen" to "musste",
        "sollen" to "sollte",
        "wollen" to "wollte",
        "dürfen" to "durfte",
        "mögen" to "mochte",
        "bleiben" to "blieb",
        "heißen" to "hieß",
        "heissen" to "hieß",
        "rufen" to "rief",
        "schließen" to "schloss",
        "schliessen" to "schloss",
        "verlieren" to "verlor",
        "ziehen" to "zog",
        "gewinnen" to "gewann",
        "schwimmen" to "schwamm",
        "bitten" to "bat",
        "lassen" to "ließ",
        "reiten" to "ritt",
        "scheinen" to "schien",
        "schneiden" to "schnitt",
        "einladen" to "lud ein",
        "mitnehmen" to "nahm mit",
        "anrufen" to "rief an",
        "aufstehen" to "stand auf",
        "fernsehen" to "sah fern",
        "mitkommen" to "kam mit",
        "arbeiten" to "arbeitete",
        "wohnen" to "wohnte",
        "fragen" to "fragte",
        "spielen" to "spielte",
        "machen" to "machte",
        "suchen" to "suchte",
        "kaufen" to "kaufte",
        "warten" to "wartete",
        "glauben" to "glaubte",
        "danken" to "dankte",
        "hoffen" to "hoffte",
        "freuen" to "freute",
        "interessieren" to "interessierte",
        "gehören" to "gehörte"
    )

    private val grammarNotesMap = mapOf(
        "warten" to listOf(GrammarNote("auf", "Akk")),
        "warten auf" to listOf(GrammarNote("auf", "Akk")),
        "denken" to listOf(GrammarNote("an", "Akk")),
        "denken an" to listOf(GrammarNote("an", "Akk")),
        "glauben" to listOf(GrammarNote("an", "Akk")),
        "glauben an" to listOf(GrammarNote("an", "Akk")),
        "hoffen" to listOf(GrammarNote("auf", "Akk")),
        "hoffen auf" to listOf(GrammarNote("auf", "Akk")),
        "entscheiden" to listOf(GrammarNote("für", "Akk")),
        "sich entscheiden für" to listOf(GrammarNote("für", "Akk")),
        "freuen" to listOf(GrammarNote("auf / über", "Akk")),
        "interessieren" to listOf(GrammarNote("für", "Akk")),
        "sich interessieren für" to listOf(GrammarNote("für", "Akk")),
        "helfen" to listOf(GrammarNote("Dat-object", "Dat")),
        "helfen + dat" to listOf(GrammarNote("Dat-object", "Dat")),
        "sprechen" to listOf(GrammarNote("mit", "Dat")),
        "sprechen mit" to listOf(GrammarNote("mit", "Dat")),
        "arbeiten" to listOf(GrammarNote("an", "Dat")),
        "arbeiten an" to listOf(GrammarNote("an", "Dat")),
        "gehören" to listOf(GrammarNote("zu", "Dat")),
        "gehören zu" to listOf(GrammarNote("zu", "Dat")),
        "danken" to listOf(GrammarNote("Dativ", "Dat"), GrammarNote("für", "Akk")),
        "fragen" to listOf(GrammarNote("nach", "Dat")),
        "fragen nach" to listOf(GrammarNote("nach", "Dat")),
        "suchen" to listOf(GrammarNote("nach", "Dat")),
        "suchen nach" to listOf(GrammarNote("nach", "Dat"))
    )

    fun getVerbInfo(vocab: VocabularyEntity): VerbInfo {
        val wordRaw = vocab.word.trim()
        val wordPos = wordRaw.lowercase()
        
        // 1. Infinitive (clean spelling, removing "sich" if written before the word for internal checks)
        val infinitive = if (wordPos.startsWith("sich ")) {
            wordRaw.substring(5).trim()
        } else {
            wordRaw
        }
        val cleanInfinitive = infinitive.lowercase()

        // 2. Präteritum selection
        var praeteritum = vocab.praeteritumForm.trim()
        if (praeteritum.isEmpty() || praeteritum.equals("N/A", ignoreCase = true)) {
            praeteritum = praeteritumMap[cleanInfinitive] ?: ""
        }
        if (praeteritum.isEmpty()) {
            // Check original input directly
            praeteritum = praeteritumMap[wordPos] ?: ""
        }
        if (praeteritum.isEmpty()) {
            // Auto generation for missing regular verbs
            praeteritum = autoGeneratePraeteritum(infinitive)
        }

        // 3. Perfekt selection
        var perfekt = vocab.perfektForm.trim()
        if (perfekt.isEmpty() || perfekt.equals("N/A", ignoreCase = true)) {
            perfekt = autoGeneratePerfekt(infinitive)
        }

        // 4. Verb Types detection
        val types = mutableListOf<String>()
        
        // Regular vs Irregular
        val isIrregular = isIrregularVerb(cleanInfinitive, perfekt)
        if (isIrregular) {
            types.add("Irregular Verb")
        } else {
            types.add("Regular Verb")
        }

        // Separable (Trennbar) prefixes: ab, an, auf, aus, bei, ein, fest, mit, nach, vor, weg, zu, zurück, zusammen
        val separablePrefixes = listOf(
            "ab", "an", "auf", "aus", "bei", "ein", "fest", "mit", "nach", "vor", "weg", "zu", "zurück", "zusammen"
        )
        val isTrennbar = separablePrefixes.any { prefix -> 
            cleanInfinitive.startsWith(prefix) && cleanInfinitive.length > prefix.length + 1
        }
        if (isTrennbar) {
            types.add("Trennbar")
        }

        // Non-separable (Nicht trennbar) prefixes: be, emp, ent, er, ge, miss, ver, zer
        val inseparablePrefixes = listOf(
            "be", "emp", "ent", "er", "ge", "miss", "ver", "zer"
        )
        val isInseparable = inseparablePrefixes.any { prefix ->
            cleanInfinitive.startsWith(prefix) && cleanInfinitive.length > prefix.length + 1
        }
        if (isInseparable) {
            types.add("Nicht trennbar")
        }

        // Reflexive Verb check
        val isReflexive = wordPos.contains("sich") || vocab.exampleSentence.lowercase().contains(" mich ") || vocab.exampleSentence.lowercase().contains(" dich ") || vocab.exampleSentence.lowercase().contains(" sich ")
        if (isReflexive) {
            types.add("Reflexive Verb")
        }

        // 5. Grammar notes parsing
        val grammarList = mutableListOf<GrammarNote>()
        if (vocab.grammarForm.trim().isNotEmpty()) {
            val forms = vocab.grammarForm.split(",")
            forms.forEach { form ->
                val f = form.trim()
                val parts = f.split("+")
                if (parts.size >= 2) {
                    val prepName = parts[0].trim()
                    val caseRaw = parts[1].trim()
                    val isDat = caseRaw.contains("dat", ignoreCase = true) || caseRaw.contains("dative", ignoreCase = true)
                    val caseStr = if (isDat) "Dat" else "Akk"
                    grammarList.add(GrammarNote(prepName, caseStr))
                } else if (f.isNotEmpty()) {
                    grammarList.add(GrammarNote(f, "Akk"))
                }
            }
        } else {
            // Direct map lookup
            val explicitNotes = grammarNotesMap[cleanInfinitive] ?: grammarNotesMap[wordPos]
            if (explicitNotes != null) {
                grammarList.addAll(explicitNotes)
            } else {
                // Smart auto-detection based on sentence preposition & case markers
                val sentence = vocab.exampleSentence.lowercase()
                
                // Check directional preposition Akkusativ markers
                val AkkPreps = listOf("auf das", "auf einen", "auf eine", "an das", "an einen", "an eine", "für einen", "für eine", "für das", "über das", "über einen", "über eine")
                val DatPreps = listOf("mit dem", "mit einem", "mit einer", "mit der", "nach dem", "nach einem", "nach einer", "nach der", "zu dem", "zu der", "zu einem", "zu einer", "bei dem", "bei einem", "bei einer", "bei der")
                
                val foundAkkPrep = AkkPreps.find { sentence.contains(it) }
                val foundDatPrep = DatPreps.find { sentence.contains(it) }

                if (foundAkkPrep != null) {
                    val prepName = foundAkkPrep.split(" ").first()
                    grammarList.add(GrammarNote(prepName, "Akk"))
                } else if (foundDatPrep != null) {
                    val prepName = foundDatPrep.split(" ").first()
                    grammarList.add(GrammarNote(prepName, "Dat"))
                } else {
                    // Generics based on dative / accusative noun cases
                    if (sentence.contains(" mir ") || sentence.contains(" dir ") || sentence.contains(" ihm ") || sentence.contains(" ihr ") || sentence.contains(" dem ") || sentence.contains(" einem ") || sentence.contains(" einer ")) {
                        grammarList.add(GrammarNote("Object", "Dat"))
                    } else if (sentence.contains(" mich ") || sentence.contains(" dich ") || sentence.contains(" ihn ") || sentence.contains(" uns ") || sentence.contains(" euch ") || sentence.contains(" den ") || sentence.contains(" einen ")) {
                        grammarList.add(GrammarNote("Object", "Akk"))
                    }
                }
            }
        }

        return VerbInfo(
            infinitive = wordRaw,
            praeteritum = praeteritum,
            perfekt = perfekt,
            verbTypes = types,
            englishMeaning = vocab.englishMeaning.trim(),
            banglaMeaning = vocab.banglaMeaning.trim(),
            grammarNotes = grammarList,
            exampleSentence = vocab.exampleSentence,
            exampleTranslation = vocab.exampleTranslation.ifEmpty { vocab.exampleTranslationBangla }
        )
    }

    private fun autoGeneratePraeteritum(infinitive: String): String {
        val word = infinitive.trim().lowercase()
        if (word.length <= 2) return word
        
        val stem = if (word.endsWith("en")) {
            word.substring(0, word.length - 2)
        } else if (word.endsWith("n")) {
            word.substring(0, word.length - 1)
        } else {
            word
        }

        return when {
            // Verbs ending in t, d, m, n after consonants need an 'e' before 'te'
            stem.endsWith("t") || stem.endsWith("d") || 
            (stem.endsWith("m") && !stem.endsWith("mm")) || 
            (stem.endsWith("n") && !stem.endsWith("nn") && !stem.endsWith("rn") && !stem.endsWith("ln")) -> {
                stem + "ete"
            }
            else -> {
                stem + "te"
            }
        }
    }

    private fun autoGeneratePerfekt(infinitive: String): String {
        val word = infinitive.trim().lowercase()
        if (word.length <= 2) return "ge$word"

        val stem = if (word.endsWith("en")) {
            word.substring(0, word.length - 2)
        } else if (word.endsWith("n")) {
            word.substring(0, word.length - 1)
        } else {
            word
        }

        // Verbs with inseparable prefixes do not get a "ge-" prefix in Perfekt
        val inseparablePrefixes = listOf("be", "emp", "ent", "er", "ge", "miss", "ver", "zer")
        val hasInseparable = inseparablePrefixes.any { word.startsWith(it) && word.length > it.length + 1 }
        
        // Verbs ending in "-ieren" (e.g. studieren, interessieren) do not get "ge-" prefix
        val endsWithIeren = word.endsWith("ieren")

        // Helper verbs (motion usually uses be/ist reisen -> ist gereist)
        val auxiliary = if (word == "gehen" || word == "reisen" || word.contains("kommen") || word.contains("fahren") || word.contains("fliegen") || word.contains("laufen")) {
            "ist"
        } else {
            "hat"
        }

        val suffix = when {
            stem.endsWith("t") || stem.endsWith("d") -> "et"
            else -> "t"
        }

        return when {
            endsWithIeren -> {
                "$auxiliary ${stem}t"
            }
            hasInseparable -> {
                "$auxiliary $stem$suffix"
            }
            else -> {
                "$auxiliary ge$stem$suffix"
            }
        }
    }

    private fun isIrregularVerb(infinitive: String, perfektForm: String): Boolean {
        val p = perfektForm.trim().lowercase()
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
        if (irregularVerbs.contains(infinitive)) return true
        if (p.endsWith("en") && (p.contains("ge") || irregularVerbs.any { p.contains(it) })) return true
        return false
    }
}
