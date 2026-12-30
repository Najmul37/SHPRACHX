package com.example.view

import com.example.data.database.ThemaEntity
import com.example.data.database.VocabThemaLinkEntity
import com.example.data.database.VocabularyEntity

data class ThemaWithCount(
    val thema: ThemaEntity,
    val wordCount: Int
)

data class TopicVerbConfig(
    val frontAspect: String = "Bangla / English",
    val backAspect: String = "Verb",
    val modes: Set<String> = setOf("MEANING")
)

data class TopicAdjectiveConfig(
    val frontAspect: String = "Bangla / English",
    val backAspect: String = "Positive",
    val modes: Set<String> = setOf("MEANING")
)

data class TopicQuestionItem(
    val vocabId: Int,
    val wordType: String, // "Noun", "Verb", "Adjective", or specific Other subtype ("Adverb", "Conjunction", etc.)
    val mode: String,     // "ARTICLE", "MEANING", "TYPED"
    val frontAspect: String = "",
    val backAspect: String = ""
)

object TopicPracticeEngine {

    /**
     * Strictly filters vocabulary by Level + Thema ID via multi-Thema links and primary themaId,
     * and excludes deleted words.
     */
    fun filterTopicWords(
        allVocab: List<VocabularyEntity>,
        level: String,
        themaId: String,
        allLinks: List<VocabThemaLinkEntity> = emptyList()
    ): List<VocabularyEntity> {
        if (level.isBlank() || themaId.isBlank()) return emptyList()
        val linkedVocabIds = allLinks
            .filter { it.themaId == themaId && it.cefrLevel.equals(level, ignoreCase = true) }
            .map { it.vocabId }
            .toSet()
        return allVocab.filter { vocab ->
            !vocab.isDeleted && (
                vocab.id in linkedVocabIds ||
                    (vocab.cefrLevel.equals(level, ignoreCase = true) && vocab.themaId == themaId)
                )
        }
    }

    /**
     * Returns non-empty active Themen belonging strictly to [level], sorted by Thema number.
     */
    fun getValidThemasForLevel(
        allThemas: List<ThemaEntity>,
        allVocab: List<VocabularyEntity>,
        level: String,
        allLinks: List<VocabThemaLinkEntity> = emptyList()
    ): List<ThemaWithCount> {
        val activeVocab = allVocab.filter { !it.isDeleted }
        val activeIdsByThema = mutableMapOf<String, MutableSet<Int>>()
        allLinks
            .filter { it.cefrLevel.equals(level, ignoreCase = true) }
            .forEach { link ->
                activeIdsByThema.getOrPut(link.themaId) { mutableSetOf() }.add(link.vocabId)
            }

        return allThemas
            .filter { !it.isDeleted && it.cefrLevel.equals(level, ignoreCase = true) }
            .sortedWith(compareBy<ThemaEntity> { it.themaNumber }.thenBy { it.createdAt }.thenBy { it.themaId })
            .mapNotNull { thema ->
                val linkedIds = activeIdsByThema[thema.themaId].orEmpty()
                val count = activeVocab.count { vocab ->
                    vocab.id in linkedIds ||
                        (vocab.cefrLevel.equals(level, ignoreCase = true) && vocab.themaId == thema.themaId)
                }
                if (count > 0) ThemaWithCount(thema, count) else null
            }
    }

    /**
     * Resolves canonical article ("der", "die", "das") for Noun Article Practice eligibility.
     */
    fun hasNounArticle(noun: VocabularyEntity): Boolean {
        val art = noun.article.trim().lowercase()
        if (art in listOf("der", "die", "das")) return true
        val w = noun.word.trim().lowercase()
        return w.startsWith("der ") || w.startsWith("die ") || w.startsWith("das ")
    }

    /**
     * Ensures a Noun has its article populated if present in `word` prefix so ArticlePracticeCard works cleanly.
     */
    fun normalizeNounForPractice(noun: VocabularyEntity): VocabularyEntity {
        if (noun.article.isNotBlank()) return noun
        val lower = noun.word.trim().lowercase()
        val inferred = when {
            lower.startsWith("der ") -> "der"
            lower.startsWith("die ") -> "die"
            lower.startsWith("das ") -> "das"
            else -> ""
        }
        return if (inferred.isNotEmpty()) noun.copy(article = inferred) else noun
    }

    /**
     * Returns distinct present "Other" subtypes (anything other than Noun, Verb, Adjective),
     * preserving canonical display order.
     */
    fun getPresentOtherSubtypes(themaWords: List<VocabularyEntity>): List<String> {
        val preferredOrder = listOf("Adverb", "Conjunction", "Preposition", "Conjunction / Preposition", "Other")
        val present = themaWords
            .filter {
                !it.partOfSpeech.equals("Noun", ignoreCase = true) &&
                    !it.partOfSpeech.equals("Verb", ignoreCase = true) &&
                    !it.partOfSpeech.equals("Adjective", ignoreCase = true)
            }
            .map { it.partOfSpeech.trim().ifEmpty { "Other" } }
            .distinct()

        return present.sortedWith(
            compareBy<String> {
                val idx = preferredOrder.indexOfFirst { p -> p.equals(it, ignoreCase = true) }
                if (idx >= 0) idx else Int.MAX_VALUE
            }.thenBy { it.lowercase() }
        )
    }

    /**
     * Builds the combined multi-type Topic Practice question queue based on selected modes.
     */
    fun buildTopicQuestionQueue(
        themaWords: List<VocabularyEntity>,
        nounModes: Set<String>,
        verbConfig: TopicVerbConfig,
        adjectiveConfig: TopicAdjectiveConfig,
        otherSubtypeModes: Map<String, Set<String>>,
        isShuffle: Boolean
    ): List<TopicQuestionItem> {
        val items = mutableListOf<TopicQuestionItem>()

        // 1. Nouns
        val nouns = themaWords.filter { it.partOfSpeech.equals("Noun", ignoreCase = true) }
        if (nouns.isNotEmpty()) {
            if ("ARTICLE" in nounModes) {
                nouns.filter { hasNounArticle(it) }.forEach { noun ->
                    items.add(TopicQuestionItem(vocabId = noun.id, wordType = "Noun", mode = "ARTICLE"))
                }
            }
            if ("MEANING" in nounModes) {
                nouns.forEach { noun ->
                    items.add(TopicQuestionItem(vocabId = noun.id, wordType = "Noun", mode = "MEANING"))
                }
            }
            if ("TYPED" in nounModes) {
                nouns.forEach { noun ->
                    items.add(TopicQuestionItem(vocabId = noun.id, wordType = "Noun", mode = "TYPED"))
                }
            }
        }

        // 2. Verbs
        val verbs = themaWords.filter { it.partOfSpeech.equals("Verb", ignoreCase = true) }
        if (verbs.isNotEmpty() && verbConfig.modes.isNotEmpty()) {
            val eligibleVerbs = verbs.filter { verb ->
                val frontOk = when (verbConfig.frontAspect) {
                    "Präteritum" -> verb.praeteritumForm.isNotBlank()
                    "Perfekt" -> verb.perfektForm.isNotBlank()
                    else -> true
                }
                val backOk = when (verbConfig.backAspect) {
                    "Präteritum" -> verb.praeteritumForm.isNotBlank()
                    "Perfekt" -> verb.perfektForm.isNotBlank()
                    else -> true
                }
                frontOk && backOk
            }.ifEmpty { verbs }

            verbConfig.modes.forEach { mode ->
                eligibleVerbs.forEach { verb ->
                    items.add(
                        TopicQuestionItem(
                            vocabId = verb.id,
                            wordType = "Verb",
                            mode = mode,
                            frontAspect = verbConfig.frontAspect,
                            backAspect = verbConfig.backAspect
                        )
                    )
                }
            }
        }

        // 3. Adjectives
        val adjectives = themaWords.filter { it.partOfSpeech.equals("Adjective", ignoreCase = true) }
        if (adjectives.isNotEmpty() && adjectiveConfig.modes.isNotEmpty()) {
            val eligibleAdjectives = adjectives.filter { adj ->
                val frontOk = when (adjectiveConfig.frontAspect) {
                    "Comparative" -> adj.comparativeForm.isNotBlank()
                    "Superlative" -> adj.superlativeForm.isNotBlank()
                    else -> true
                }
                val backOk = when (adjectiveConfig.backAspect) {
                    "Comparative" -> adj.comparativeForm.isNotBlank()
                    "Superlative" -> adj.superlativeForm.isNotBlank()
                    else -> true
                }
                frontOk && backOk
            }.ifEmpty { adjectives }

            adjectiveConfig.modes.forEach { mode ->
                eligibleAdjectives.forEach { adj ->
                    items.add(
                        TopicQuestionItem(
                            vocabId = adj.id,
                            wordType = "Adjective",
                            mode = mode,
                            frontAspect = adjectiveConfig.frontAspect,
                            backAspect = adjectiveConfig.backAspect
                        )
                    )
                }
            }
        }

        // 4. Other subtypes (Adverb, Conjunction, Preposition, Conjunction / Preposition, Other, etc.)
        val others = themaWords.filter {
            !it.partOfSpeech.equals("Noun", ignoreCase = true) &&
                !it.partOfSpeech.equals("Verb", ignoreCase = true) &&
                !it.partOfSpeech.equals("Adjective", ignoreCase = true)
        }
        others.forEach { word ->
            val subtype = word.partOfSpeech.trim().ifEmpty { "Other" }
            val selectedModes = otherSubtypeModes[subtype] ?: emptySet()
            selectedModes.forEach { mode ->
                items.add(TopicQuestionItem(vocabId = word.id, wordType = subtype, mode = mode))
            }
        }

        return if (isShuffle) items.shuffled() else items
    }
}
