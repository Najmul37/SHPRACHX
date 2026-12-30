package com.example.view

import com.example.data.database.ThemaEntity
import com.example.data.database.VocabThemaLinkEntity
import com.example.data.database.VocabularyEntity
import java.text.Normalizer
import java.util.Locale

data class AssignedThemaVocabItem(
    val vocab: VocabularyEntity,
    val memberships: List<ThemaMembershipInfo>
)

data class LevelVocabularyPartition(
    val availableWords: List<VocabularyEntity>,
    val assignedWords: List<AssignedThemaVocabItem>
)

data class FilteredLevelVocabulary(
    val availableWords: List<VocabularyEntity>,
    val assignedWords: List<AssignedThemaVocabItem>
)

object ThemaCreatorEngine {

    /**
     * Partitions active vocabulary belonging strictly to [selectedLevel] into:
     * 1. [LevelVocabularyPartition.availableWords] — unassigned to any active Thema
     * 2. [LevelVocabularyPartition.assignedWords] — already assigned to one or more active Themen (blocked)
     *
     * Deleted records and words from other CEFR levels are strictly excluded.
     */
    fun partitionLevelVocabulary(
        allVocab: List<VocabularyEntity>,
        allThemas: List<ThemaEntity>,
        allLinks: List<VocabThemaLinkEntity>,
        selectedLevel: String
    ): LevelVocabularyPartition {
        val cleanLevel = selectedLevel.trim()
        if (cleanLevel.isEmpty()) {
            return LevelVocabularyPartition(emptyList(), emptyList())
        }

        val available = mutableListOf<VocabularyEntity>()
        val assigned = mutableListOf<AssignedThemaVocabItem>()

        allVocab
            .asSequence()
            .filter { !it.isDeleted && it.cefrLevel.equals(cleanLevel, ignoreCase = true) }
            .sortedWith(compareBy<VocabularyEntity> { it.word.lowercase(Locale.ROOT) }.thenBy { it.id })
            .forEach { vocab ->
                val memberships = SmartDuplicateEngine.resolveActiveThemaMemberships(
                    existing = vocab,
                    allThemas = allThemas,
                    allLinks = allLinks
                )
                if (memberships.isEmpty()) {
                    available.add(vocab)
                } else {
                    assigned.add(AssignedThemaVocabItem(vocab = vocab, memberships = memberships))
                }
            }

        return LevelVocabularyPartition(
            availableWords = available,
            assignedWords = assigned
        )
    }

    /**
     * Normalizes text with Unicode NFC + trimmed collapsed whitespace + ROOT lowercase,
     * preserving German umlauts/Eszett (ä, ö, ü, ß) and Bengali Unicode scripts.
     */
    fun normalizeSearchQuery(raw: String): String {
        val nfc = Normalizer.normalize(raw, Normalizer.Form.NFC)
        return nfc.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)
    }

    fun matchesSearchQuery(vocab: VocabularyEntity, rawQuery: String): Boolean {
        val q = normalizeSearchQuery(rawQuery)
        if (q.isEmpty()) return true

        val german = normalizeSearchQuery(vocab.word)
        val english = normalizeSearchQuery(vocab.englishMeaning)
        val bangla = normalizeSearchQuery(vocab.banglaMeaning)

        return german.contains(q) || english.contains(q) || bangla.contains(q)
    }

    fun filterPartitionBySearch(
        partition: LevelVocabularyPartition,
        rawQuery: String
    ): FilteredLevelVocabulary {
        val q = normalizeSearchQuery(rawQuery)
        if (q.isEmpty()) {
            return FilteredLevelVocabulary(
                availableWords = partition.availableWords,
                assignedWords = partition.assignedWords
            )
        }
        return FilteredLevelVocabulary(
            availableWords = partition.availableWords.filter { matchesSearchQuery(it, q) },
            assignedWords = partition.assignedWords.filter { matchesSearchQuery(it.vocab, q) }
        )
    }

    fun hasDuplicateThemaNameInLevel(
        allThemas: List<ThemaEntity>,
        level: String,
        themaName: String,
        excludeThemaId: String? = null
    ): Boolean {
        val normalizedTarget = SmartDuplicateEngine.normalizeCasePreservingGerman(themaName)
        if (normalizedTarget.isEmpty()) return false
        return allThemas.any { thema ->
            !thema.isDeleted &&
                thema.themaId != excludeThemaId &&
                thema.cefrLevel.equals(level.trim(), ignoreCase = true) &&
                SmartDuplicateEngine.normalizeCasePreservingGerman(thema.themaName) == normalizedTarget
        }
    }

    fun validateThemaNameForCreation(
        allThemas: List<ThemaEntity>,
        level: String,
        themaName: String
    ): String? {
        val trimmed = themaName.trim()
        return when {
            trimmed.isEmpty() -> "Please enter a Thema name."
            hasDuplicateThemaNameInLevel(allThemas, level, trimmed) ->
                "A Thema named \"$trimmed\" already exists in Level ${level.uppercase()}."
            else -> null
        }
    }

    fun validateThemaNameForRename(
        allThemas: List<ThemaEntity>,
        themaToRename: ThemaEntity,
        newName: String
    ): String? {
        val trimmed = newName.trim()
        return when {
            trimmed.isEmpty() -> "Please enter a Thema name."
            hasDuplicateThemaNameInLevel(
                allThemas = allThemas,
                level = themaToRename.cefrLevel,
                themaName = trimmed,
                excludeThemaId = themaToRename.themaId
            ) -> "A Thema named \"$trimmed\" already exists in Level ${themaToRename.cefrLevel.uppercase()}."
            else -> null
        }
    }

    /**
     * Case-insensitive, NFC-normalized search across a Thema's name and number
     * (matches e.g. "lit", "literature", "2", "02", or "thema 02").
     */
    fun matchesThemaSearchQuery(thema: ThemaEntity, rawQuery: String): Boolean {
        val q = normalizeSearchQuery(rawQuery)
        if (q.isEmpty()) return true
        val normalizedName = normalizeSearchQuery(thema.themaName)
        val rawNum = thema.themaNumber.toString()
        val paddedNum = rawNum.padStart(2, '0')
        val labeledNum = "thema $paddedNum"
        val labeledRaw = "thema $rawNum"
        return normalizedName.contains(q) ||
            rawNum == q ||
            paddedNum.contains(q) ||
            labeledNum.contains(q) ||
            labeledRaw.contains(q)
    }

    /**
     * Computes the next consecutive per-Level display number (01, 02, 03, ...)
     * based strictly on active (non-deleted) Themen in [level].
     */
    fun computeNextThemaNumber(allThemas: List<ThemaEntity>, level: String): Int {
        val cleanLevel = level.trim()
        if (cleanLevel.isEmpty()) return 1
        val activeCount = allThemas.count {
            !it.isDeleted && it.cefrLevel.equals(cleanLevel, ignoreCase = true)
        }
        return activeCount + 1
    }
}
