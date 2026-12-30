package com.example.view

import androidx.compose.ui.graphics.Color
import com.example.data.database.VocabularyEntity
import com.example.data.database.normalizeGermanWord

data class NounPluralPatternSupport(
    val detectedPattern: String, // e.g., "+ -e", "+ -en", "+ umlaut + -er", "no change", etc.
    val isIrregularPlural: Boolean,
    val hasUmlautChange: Boolean
)

data class NounInfo(
    val baseNoun: String, // e.g. "Buch"
    val article: String, // "der", "die", "das" or ""
    val pluralForm: String, // e.g. "die Bücher"
    val pluralPattern: String, // e.g., "+ umlaut + -er"
    val englishMeaning: String,
    val banglaMeaning: String,
    val exampleSentence: String,
    val exampleTranslation: String,
    val genderColorLight: Color,
    val genderColorDark: Color,
    val pluralPatternSupport: NounPluralPatternSupport
)

object NounHelper {

    val SoftBlueLight = Color(0xFF1E88E5)
    val SoftBlueDark = Color(0xFF90CAF9)

    val SoftPinkLight = Color(0xFFD81B60)
    val SoftPinkDark = Color(0xFFF48FB1)

    val SoftGreenLight = Color(0xFF2E7D32)
    val SoftGreenDark = Color(0xFFA5D6A7)

    val DefaultGrayLight = Color(0xFF757575)
    val DefaultGrayDark = Color(0xFFB0BEC5)

    /**
     * Clean noun by stripping leading articles to obtain raw root (e.g., "die Schule" -> "Schule").
     */
    fun cleanNoun(text: String): String {
        val trimmed = text.trim()
        val low = trimmed.lowercase()
        return when {
            low.startsWith("der ") -> trimmed.substring(4).trim()
            low.startsWith("die ") -> trimmed.substring(4).trim()
            low.startsWith("das ") -> trimmed.substring(4).trim()
            low.startsWith("die") && trimmed.length > 3 -> trimmed.substring(3).trim()
            else -> trimmed
        }
    }

    fun isNoPluralMarker(plural: String): Boolean {
        val clean = plural.trim().lowercase()
        if (clean.isEmpty()) return false
        return clean == "—" ||
            clean == "-" ||
            clean == "--" ||
            clean == "n/a" ||
            clean == "none" ||
            clean.contains("no plural") ||
            clean.contains("uncountable") ||
            clean.contains("singular only")
    }

    /**
     * Detects plural pattern based on singular and plural strings.
     */
    fun detectPluralPattern(singular: String, plural: String): String {
        if (isNoPluralMarker(plural)) {
            return "no plural"
        }
        val singClean = cleanNoun(singular)
        val plurClean = cleanNoun(plural)

        if (singClean.isEmpty() || plurClean.isEmpty() || singClean.equals(plurClean, ignoreCase = true)) {
            // Check if there is an umlaut change
            val hasUmlaut = checkUmlautChange(singClean, plurClean)
            return if (hasUmlaut) "+ umlaut" else "no change"
        }

        val singLow = singClean.lowercase()
        val plurLow = plurClean.lowercase()

        val hasUmlaut = checkUmlautChange(singLow, plurLow)

        return when {
            plurLow.endsWith("innen") -> "+ -innen"
            plurLow.endsWith("nen") -> "+ -nen"
            plurLow.endsWith("en") -> if (hasUmlaut) "+ umlaut + -en" else "+ -en"
            plurLow.endsWith("ern") -> if (hasUmlaut) "+ umlaut + -ern" else "+ -ern"
            plurLow.endsWith("er") -> if (hasUmlaut) "+ umlaut + -er" else "+ -er"
            plurLow.endsWith("n") -> if (hasUmlaut) "+ umlaut + -n" else "+ -n"
            plurLow.endsWith("e") -> if (hasUmlaut) "+ umlaut + -e" else "+ -e"
            plurLow.endsWith("s") -> "+ -s"
            else -> if (hasUmlaut) "+ umlaut" else "no change"
        }
    }

    private fun checkUmlautChange(singular: String, plural: String): Boolean {
        val s = singular.lowercase()
        val p = plural.lowercase()
        val singVowels = s.contains('a') || s.contains('o') || s.contains('u')
        val plurUmlauts = p.contains('ä') || p.contains('ö') || p.contains('ü')
        return singVowels && plurUmlauts
    }

    /**
     * Processes a Noun vocabulary item into structured NounInfo.
     */
    fun getNounInfo(vocab: VocabularyEntity): NounInfo {
        val rawWord = vocab.word.trim()
        val cleanWord = cleanNoun(rawWord)
        
        // Ensure article is properly populated (fallback to parsing if empty in database)
        var detectedArt = vocab.article.trim().lowercase()
        if (detectedArt.isEmpty()) {
            val lowercaseWord = rawWord.lowercase()
            detectedArt = when {
                lowercaseWord.startsWith("der ") -> "der"
                lowercaseWord.startsWith("die ") -> "die"
                lowercaseWord.startsWith("das ") -> "das"
                else -> ""
            }
        }

        val pluralVal = vocab.pluralForm.trim()
        val displayPlural = when {
            pluralVal.isEmpty() -> "die " + cleanWord + "n"
            isNoPluralMarker(pluralVal) -> pluralVal
            pluralVal.startsWith("die ", ignoreCase = true) -> pluralVal
            else -> "die $pluralVal"
        }

        val pattern = if (vocab.pluralPattern.isNotBlank()) {
            vocab.pluralPattern.trim()
        } else {
            detectPluralPattern(cleanWord, displayPlural)
        }
        val hasUmlaut = !isNoPluralMarker(pluralVal) && checkUmlautChange(cleanWord, displayPlural)

        // Gender Colors
        val (lightColor, darkColor) = when (detectedArt) {
            "der" -> Pair(SoftBlueLight, SoftBlueDark)
            "die" -> Pair(SoftPinkLight, SoftPinkDark)
            "das" -> Pair(SoftGreenLight, SoftGreenDark)
            else -> Pair(DefaultGrayLight, DefaultGrayDark)
        }

        return NounInfo(
            baseNoun = cleanWord,
            article = detectedArt,
            pluralForm = displayPlural,
            pluralPattern = pattern,
            englishMeaning = vocab.englishMeaning.trim(),
            banglaMeaning = vocab.banglaMeaning.trim(),
            exampleSentence = vocab.exampleSentence.trim(),
            exampleTranslation = vocab.exampleTranslation.ifEmpty { vocab.exampleTranslationBangla }.trim(),
            genderColorLight = lightColor,
            genderColorDark = darkColor,
            pluralPatternSupport = NounPluralPatternSupport(
                detectedPattern = pattern,
                isIrregularPlural = pattern.contains("umlaut"),
                hasUmlautChange = hasUmlaut
            )
        )
    }
}
