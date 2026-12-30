package com.example.view

import com.example.data.database.VocabularyEntity
import com.example.data.database.getAdjectiveForms

data class AdjectiveEndingSupport(
    val hasEEndingBeforeEr: Boolean,    // e.g., fit -> fittesten (true)
    val isIrregularSuperlative: Boolean  // e.g., nah -> am nächsten
)

data class AdjectiveInfo(
    val baseWord: String,
    val positive: String,
    val comparative: String,
    val superlative: String,
    val englishMeaning: String,
    val banglaMeaning: String,
    val exampleSentence: String,
    val exampleTranslation: String,
    
    // Future AI generation and parsing support
    val hasUmlautChange: Boolean,
    val comparisonPattern: String, // "Regular", "Irregular", "e-elision"
    val endingSupport: AdjectiveEndingSupport
)

object AdjectiveHelper {

    /**
     * Map of irregular adjectives for comprehensive structural coverage.
     */
    private val irregularMap = mapOf(
        "gut" to Triple("gut", "besser", "am besten"),
        "viel" to Triple("viel", "mehr", "am meisten"),
        "gern" to Triple("gern", "lieber", "am liebsten"),
        "hoch" to Triple("hoch", "höher", "am höchsten"),
        "groß" to Triple("groß", "größer", "am größten"),
        "gros" to Triple("groß", "größer", "am größten"),
        "nah" to Triple("nah", "näher", "am nächsten")
    )

    /**
     * Processes a vocabulary item of type "adjective" and produces a structured AdjectiveInfo object.
     */
    fun getAdjectiveInfo(vocab: VocabularyEntity): AdjectiveInfo {
        val rawWord = vocab.word.trim()
        val keyWord = rawWord.lowercase()
        
        // 1. Retrieve comparison forms using existing native/specials or intelligent falls
        val forms = getAdjectiveForms(rawWord)
        val positive = rawWord
        
        val comparative = if (vocab.comparativeForm.trim().isNotEmpty()) {
            vocab.comparativeForm.trim()
        } else {
            forms.second
        }
        
        val superlative = if (vocab.superlativeForm.trim().isNotEmpty()) {
            vocab.superlativeForm.trim()
        } else {
            forms.third
        }

        // 2. Umlaut change detection
        val hasUmlautChange = detectUmlautChange(positive, comparative)

        // 3. Comparison Pattern detection
        val pattern = detectComparisonPattern(positive, comparative)

        // 4. Ending support properties
        val endingSupport = detectEndingSupport(positive, superlative)

        return AdjectiveInfo(
            baseWord = rawWord,
            positive = positive,
            comparative = comparative,
            superlative = superlative,
            englishMeaning = vocab.englishMeaning.trim(),
            banglaMeaning = vocab.banglaMeaning.trim(),
            exampleSentence = vocab.exampleSentence.trim(),
            exampleTranslation = vocab.exampleTranslation.ifEmpty { vocab.exampleTranslationBangla }.trim(),
            hasUmlautChange = hasUmlautChange,
            comparisonPattern = pattern,
            endingSupport = endingSupport
        )
    }

    private fun detectUmlautChange(positive: String, comparative: String): Boolean {
        val pos = positive.lowercase()
        val comp = comparative.lowercase()
        
        val containsVowels = pos.contains('a') || pos.contains('o') || pos.contains('u')
        val containsUmlauts = comp.contains('ä') || comp.contains('ö') || comp.contains('ü')
        
        return containsVowels && containsUmlauts && (
            (pos.contains('a') && comp.contains('ä')) ||
            (pos.contains('o') && comp.contains('ö')) ||
            (pos.contains('u') && comp.contains('ü'))
        )
    }

    private fun detectComparisonPattern(positive: String, comparative: String): String {
        val pos = positive.lowercase()
        val comp = comparative.lowercase()
        
        if (irregularMap.containsKey(pos)) {
            return "Irregular"
        }
        
        if (pos.endsWith("el") && comp.endsWith("ler")) {
            return "e-elision"
        }
        
        if (pos.endsWith("er") && comp.endsWith("rer")) {
            return "e-elision"
        }
        
        return "Regular"
    }

    private fun detectEndingSupport(positive: String, superlative: String): AdjectiveEndingSupport {
        val pos = positive.lowercase()
        val sup = superlative.lowercase()
        
        // If superlative contains "esten" instead of "sten" (after d, t, s, ß, z, x)
        val hasEEnding = sup.endsWith("esten") || (
            (pos.endsWith("d") || pos.endsWith("t") || pos.endsWith("s") || pos.endsWith("ß") || pos.endsWith("z") || pos.endsWith("x")) &&
            sup.contains("est")
        )
        
        val isIrregularSup = pos == "gut" || pos == "viel" || pos == "gern" || pos == "hoch" || pos == "nah"
        
        return AdjectiveEndingSupport(
            hasEEndingBeforeEr = hasEEnding,
            isIrregularSuperlative = isIrregularSup
        )
    }
}
