package com.example.view

import com.example.data.database.ThemaEntity
import com.example.data.database.VocabThemaLinkEntity
import com.example.data.database.VocabularyEntity
import com.example.data.database.formatSerialNumber
import java.text.Normalizer
import java.util.Locale

enum class SmartReviewBucket {
    NEW_WORD,
    GROUP_A_UNASSIGNED,
    GROUP_B_ASSIGNED,
    POSSIBLE_MATCH
}

enum class SmartMatchConfidence {
    NONE,
    EXACT,
    POSSIBLE_REVIEW
}

enum class SmartWordAction {
    ADD_TO_NEW_THEMA,
    CREATE_AS_NEW_WORD,
    MOVE_TO_NEW_THEMA,
    KEEP_IN_BOTH_THEMEN,
    DELETE_EXISTING,
    KEEP_UNCHANGED
}

data class ThemaMembershipInfo(
    val themaId: String,
    val cefrLevel: String,
    val themaNumber: Int,
    val themaName: String
) {
    val displayLabel: String
        get() = "$cefrLevel — Thema ${formatSerialNumber(themaNumber)}: $themaName"
}

data class SmartDuplicateItem(
    val uid: String,
    val recordIndex: Int,
    val parsedEntity: VocabularyEntity,
    val bucket: SmartReviewBucket,
    val matchConfidence: SmartMatchConfidence,
    val matchReason: String,
    val matchedExisting: VocabularyEntity?,
    val currentThemas: List<ThemaMembershipInfo>,
    val isSelected: Boolean,
    val action: SmartWordAction
)

data class SmartActionSummary(
    val totalImportedRecords: Int,
    val newRecordsCount: Int,
    val groupAUnassignedCount: Int,
    val groupBAssignedCount: Int,
    val possibleMatchCount: Int,
    val addToNewThemaCount: Int,
    val createAsNewCount: Int,
    val moveToNewThemaCount: Int,
    val keepInBothCount: Int,
    val keepExistingCount: Int,
    val deleteCount: Int,
    val noActionCount: Int,
    val conflictError: String? = null
) {
    val requiresTargetThema: Boolean
        get() = (addToNewThemaCount + createAsNewCount + moveToNewThemaCount + keepInBothCount) > 0

    val hasAnyChanges: Boolean
        get() = requiresTargetThema || deleteCount > 0
}

data class SmartDuplicateAnalysis(
    val items: List<SmartDuplicateItem>,
    val intraBatchDuplicates: List<MixDuplicateRecord>,
    val invalidRecords: List<MixInvalidRecord>
) {
    val newWordItems: List<SmartDuplicateItem>
        get() = items.filter { it.bucket == SmartReviewBucket.NEW_WORD }

    val groupAItems: List<SmartDuplicateItem>
        get() = items.filter { it.bucket == SmartReviewBucket.GROUP_A_UNASSIGNED }

    val groupBItems: List<SmartDuplicateItem>
        get() = items.filter { it.bucket == SmartReviewBucket.GROUP_B_ASSIGNED }

    val possibleMatchItems: List<SmartDuplicateItem>
        get() = items.filter { it.bucket == SmartReviewBucket.POSSIBLE_MATCH }

    val hasExistingOrReviewMatches: Boolean
        get() = groupAItems.isNotEmpty() || groupBItems.isNotEmpty() || possibleMatchItems.isNotEmpty()
}

object SmartDuplicateEngine {

    /**
     * Unicode NFC normalization + collapsed whitespace + Locale.ROOT lowercase.
     * Intentionally preserves German umlauts (ä, ö, ü) and Eszett (ß).
     */
    fun normalizeWhitespaceAndUnicode(raw: String): String {
        val nfc = Normalizer.normalize(raw, Normalizer.Form.NFC)
        return nfc.trim().replace(Regex("\\s+"), " ")
    }

    fun normalizeCasePreservingGerman(raw: String): String {
        return normalizeWhitespaceAndUnicode(raw).lowercase(Locale.ROOT)
    }

    data class GermanIdentityParts(
        val fullNormalized: String,
        val article: String,
        val rootNormalized: String,
        val hasReflexiveSich: Boolean
    )

    fun extractIdentityParts(word: String, explicitArticle: String = ""): GermanIdentityParts {
        val norm = normalizeCasePreservingGerman(word)
        var article = normalizeCasePreservingGerman(explicitArticle)
        var body = norm
        if (norm.startsWith("der ") || norm.startsWith("die ") || norm.startsWith("das ")) {
            val prefixArt = norm.substring(0, 3)
            if (article.isEmpty()) article = prefixArt
            body = norm.substring(4).trim()
        }
        val hasReflexiveSich = body.startsWith("sich ")
        val rootWithoutSich = if (hasReflexiveSich) body.removePrefix("sich ").trim() else body
        return GermanIdentityParts(
            fullNormalized = norm,
            article = article,
            rootNormalized = rootWithoutSich,
            hasReflexiveSich = hasReflexiveSich
        )
    }

    private data class MatchCandidate(
        val existing: VocabularyEntity,
        val confidence: SmartMatchConfidence,
        val reason: String
    )

    /**
     * Evaluates an imported record against active vocabulary preserving German linguistic distinctions:
     * - "machen" == "Machen" -> Exact match (case-normalized with compatible POS)
     * - "der Tisch" vs "Tisch" -> Possible match for review (one lacks noun article)
     * - "der See" vs "die See" -> Distinct German nouns (different explicit articles)
     * - "fahren" vs "abfahren" -> Distinct verbs
     * - "sich erinnern" vs "erinnern" -> Possible match for review (never auto-merged)
     */
    private fun findBestMatch(
        imported: VocabularyEntity,
        activeVocab: List<VocabularyEntity>
    ): MatchCandidate? {
        val impParts = extractIdentityParts(imported.word, imported.article)
        val impPos = imported.partOfSpeech.trim()
        val impIsNoun = impPos.equals("Noun", ignoreCase = true)

        var bestPossible: MatchCandidate? = null

        for (existing in activeVocab) {
            if (existing.isDeleted) continue
            val exParts = extractIdentityParts(existing.word, existing.article)
            val exPos = existing.partOfSpeech.trim()
            val exIsNoun = exPos.equals("Noun", ignoreCase = true)

            // 1. Exact full normalized form match
            if (impParts.fullNormalized == exParts.fullNormalized) {
                if (impPos.equals(exPos, ignoreCase = true)) {
                    return MatchCandidate(
                        existing = existing,
                        confidence = SmartMatchConfidence.EXACT,
                        reason = "Exact match in ${existing.cefrLevel} vocabulary (${existing.partOfSpeech})"
                    )
                } else {
                    // Same spelling but different part of speech (e.g., Noun vs Verb/Adj) -> ask review
                    if (bestPossible == null) {
                        bestPossible = MatchCandidate(
                            existing = existing,
                            confidence = SmartMatchConfidence.POSSIBLE_REVIEW,
                            reason = "Same word with different Part of Speech (DB: ${existing.partOfSpeech} vs Import: $impPos)"
                        )
                    }
                    continue
                }
            }

            // 2. Noun identity rules: "der Tisch" vs "Tisch" (one has article, other does not)
            if (impIsNoun && exIsNoun) {
                val impBody = normalizeCasePreservingGerman(NounHelper.cleanNoun(imported.word))
                val exBody = normalizeCasePreservingGerman(NounHelper.cleanNoun(existing.word))
                if (impBody == exBody && impBody.isNotEmpty()) {
                    val bothHaveDifferentArticles =
                        impParts.article.isNotEmpty() &&
                            exParts.article.isNotEmpty() &&
                            impParts.article != exParts.article
                    if (bothHaveDifferentArticles) {
                        // Different explicit grammatical genders (e.g. der See vs die See) stay separate
                        continue
                    }
                    if (impParts.article == exParts.article && impParts.article.isNotEmpty()) {
                        return MatchCandidate(
                            existing = existing,
                            confidence = SmartMatchConfidence.EXACT,
                            reason = "Exact Noun & article match in ${existing.cefrLevel}"
                        )
                    }
                    // One has an article and the other is missing an article ("der Tisch" vs "Tisch")
                    if (bestPossible == null) {
                        bestPossible = MatchCandidate(
                            existing = existing,
                            confidence = SmartMatchConfidence.POSSIBLE_REVIEW,
                            reason = "Article check needed: DB '${existing.word}' vs Import '${imported.word}'"
                        )
                    }
                    continue
                }
            }

            // 3. Reflexive vs non-reflexive verb check ("sich erinnern" vs "erinnern"): never auto-merged
            if (impParts.hasReflexiveSich != exParts.hasReflexiveSich &&
                impParts.rootNormalized == exParts.rootNormalized &&
                impParts.rootNormalized.isNotEmpty()
            ) {
                if (bestPossible == null) {
                    bestPossible = MatchCandidate(
                        existing = existing,
                        confidence = SmartMatchConfidence.POSSIBLE_REVIEW,
                        reason = "Reflexive distinction review: DB '${existing.word}' vs Import '${imported.word}'"
                    )
                }
            }
        }

        return bestPossible
    }

    /**
     * Resolves all active Thema memberships for [existing] using both junction links and
     * legacy/primary `VocabularyEntity.themaId` metadata.
     */
    fun resolveActiveThemaMemberships(
        existing: VocabularyEntity,
        allThemas: List<ThemaEntity>,
        allLinks: List<VocabThemaLinkEntity>
    ): List<ThemaMembershipInfo> {
        val activeThemasById = allThemas.filter { !it.isDeleted }.associateBy { it.themaId }
        val deletedThemaIds = allThemas.filter { it.isDeleted }.map { it.themaId }.toSet()

        val memberships = linkedMapOf<String, ThemaMembershipInfo>()

        allLinks
            .filter { it.vocabId == existing.id && it.themaId !in deletedThemaIds }
            .forEach { link ->
                val thema = activeThemasById[link.themaId]
                if (thema != null) {
                    memberships[link.themaId] = ThemaMembershipInfo(
                        themaId = thema.themaId,
                        cefrLevel = thema.cefrLevel,
                        themaNumber = thema.themaNumber,
                        themaName = thema.themaName
                    )
                } else if (allThemas.none { it.themaId == link.themaId }) {
                    memberships[link.themaId] = ThemaMembershipInfo(
                        themaId = link.themaId,
                        cefrLevel = link.cefrLevel,
                        themaNumber = link.themaNumber,
                        themaName = link.themaName
                    )
                }
            }

        if (existing.themaId.isNotBlank() && existing.themaId !in deletedThemaIds && !memberships.containsKey(existing.themaId)) {
            val thema = activeThemasById[existing.themaId]
            if (thema != null) {
                memberships[thema.themaId] = ThemaMembershipInfo(
                    themaId = thema.themaId,
                    cefrLevel = thema.cefrLevel,
                    themaNumber = thema.themaNumber,
                    themaName = thema.themaName
                )
            } else if (existing.themaName.isNotBlank() && existing.themaNumber > 0 && allThemas.none { it.themaId == existing.themaId }) {
                memberships[existing.themaId] = ThemaMembershipInfo(
                    themaId = existing.themaId,
                    cefrLevel = existing.cefrLevel,
                    themaNumber = existing.themaNumber,
                    themaName = existing.themaName
                )
            }
        }

        return memberships.values.sortedWith(
            compareBy<ThemaMembershipInfo> { it.cefrLevel }.thenBy { it.themaNumber }
        )
    }

    /**
     * Analyzes a Mix Import validation result against the live vocabulary & Thema state,
     * classifying every candidate into NEW_WORD, GROUP_A_UNASSIGNED, GROUP_B_ASSIGNED, or POSSIBLE_MATCH.
     */
    fun analyzeMixImport(
        rawText: String,
        selectedLevel: String,
        enteredThemaName: String,
        existingVocab: List<VocabularyEntity>,
        allThemas: List<ThemaEntity>,
        allLinks: List<VocabThemaLinkEntity>
    ): Pair<MixValidationResult, SmartDuplicateAnalysis> {
        // Parse syntax & types against empty existingVocab first so DB-existing words stay in `validRecords`
        // for smart classification, while intra-batch duplicates and syntax errors are cleanly isolated.
        val structuralValidation = MixImportParser.parseAndValidate(
            rawText = rawText,
            selectedLevel = selectedLevel,
            enteredThemaName = enteredThemaName,
            existingVocab = emptyList()
        )

        val activeVocab = existingVocab.filter { !it.isDeleted }
        val reviewItems = mutableListOf<SmartDuplicateItem>()

        structuralValidation.validRecords.forEachIndexed { idx, candidate ->
            val match = findBestMatch(candidate, activeVocab)
            val memberships = if (match != null) {
                resolveActiveThemaMemberships(match.existing, allThemas, allLinks)
            } else emptyList()

            val item = when {
                match == null -> SmartDuplicateItem(
                    uid = "new_${idx}_${candidate.word}",
                    recordIndex = idx + 1,
                    parsedEntity = candidate,
                    bucket = SmartReviewBucket.NEW_WORD,
                    matchConfidence = SmartMatchConfidence.NONE,
                    matchReason = "Not in vocabulary database",
                    matchedExisting = null,
                    currentThemas = emptyList(),
                    isSelected = true,
                    action = SmartWordAction.ADD_TO_NEW_THEMA
                )
                match.confidence == SmartMatchConfidence.POSSIBLE_REVIEW -> SmartDuplicateItem(
                    uid = "possible_${idx}_${match.existing.id}_${candidate.word}",
                    recordIndex = idx + 1,
                    parsedEntity = candidate,
                    bucket = SmartReviewBucket.POSSIBLE_MATCH,
                    matchConfidence = SmartMatchConfidence.POSSIBLE_REVIEW,
                    matchReason = match.reason,
                    matchedExisting = match.existing,
                    currentThemas = memberships,
                    isSelected = false,
                    action = SmartWordAction.KEEP_UNCHANGED
                )
                memberships.isEmpty() -> SmartDuplicateItem(
                    uid = "groupA_${idx}_${match.existing.id}_${candidate.word}",
                    recordIndex = idx + 1,
                    parsedEntity = candidate,
                    bucket = SmartReviewBucket.GROUP_A_UNASSIGNED,
                    matchConfidence = SmartMatchConfidence.EXACT,
                    matchReason = match.reason,
                    matchedExisting = match.existing,
                    currentThemas = emptyList(),
                    isSelected = false,
                    action = SmartWordAction.KEEP_UNCHANGED
                )
                else -> SmartDuplicateItem(
                    uid = "groupB_${idx}_${match.existing.id}_${candidate.word}",
                    recordIndex = idx + 1,
                    parsedEntity = candidate,
                    bucket = SmartReviewBucket.GROUP_B_ASSIGNED,
                    matchConfidence = SmartMatchConfidence.EXACT,
                    matchReason = match.reason,
                    matchedExisting = match.existing,
                    currentThemas = memberships,
                    isSelected = false,
                    action = SmartWordAction.KEEP_UNCHANGED
                )
            }
            reviewItems.add(item)
        }

        // Preserve backward-compatible `MixValidationResult` counts for non-smart callers/banners
        val dbDupList = mutableListOf<MixDuplicateRecord>()
        val strictlyNewEntities = mutableListOf<VocabularyEntity>()
        val strictlyNewTypeCounts = linkedMapOf<String, Int>()

        reviewItems.forEach { item ->
            if (item.bucket == SmartReviewBucket.NEW_WORD) {
                strictlyNewEntities.add(item.parsedEntity)
                val pos = item.parsedEntity.partOfSpeech
                strictlyNewTypeCounts[pos] = (strictlyNewTypeCounts[pos] ?: 0) + 1
            } else {
                val existing = item.matchedExisting
                dbDupList.add(
                    MixDuplicateRecord(
                        recordIndex = item.recordIndex,
                        entity = item.parsedEntity,
                        reason = if (existing != null) {
                            "Already exists in vocabulary (${existing.cefrLevel} • ${existing.word})"
                        } else item.matchReason,
                        isIntraBatchDuplicate = false
                    )
                )
            }
        }

        val compatValidation = structuralValidation.copy(
            validRecords = strictlyNewEntities,
            duplicates = dbDupList + structuralValidation.duplicates,
            typeCounts = strictlyNewTypeCounts
        )

        val analysis = SmartDuplicateAnalysis(
            items = reviewItems,
            intraBatchDuplicates = structuralValidation.duplicates.filter { it.isIntraBatchDuplicate },
            invalidRecords = structuralValidation.invalidRecords
        )

        return compatValidation to analysis
    }

    fun toggleItemCheckbox(
        items: List<SmartDuplicateItem>,
        uid: String
    ): List<SmartDuplicateItem> {
        return items.map { item ->
            if (item.uid != uid) item
            else {
                val nextSelected = !item.isSelected
                val nextAction = if (nextSelected) {
                    when (item.bucket) {
                        SmartReviewBucket.NEW_WORD,
                        SmartReviewBucket.GROUP_A_UNASSIGNED,
                        SmartReviewBucket.POSSIBLE_MATCH -> SmartWordAction.ADD_TO_NEW_THEMA
                        SmartReviewBucket.GROUP_B_ASSIGNED -> SmartWordAction.KEEP_IN_BOTH_THEMEN
                    }
                } else {
                    SmartWordAction.KEEP_UNCHANGED
                }
                item.copy(isSelected = nextSelected, action = nextAction)
            }
        }
    }

    fun setItemAction(
        items: List<SmartDuplicateItem>,
        uid: String,
        action: SmartWordAction
    ): List<SmartDuplicateItem> {
        return items.map { item ->
            if (item.uid != uid) item
            else {
                val nextSelected = action != SmartWordAction.KEEP_UNCHANGED
                item.copy(isSelected = nextSelected, action = action)
            }
        }
    }

    fun selectAllInBucket(
        items: List<SmartDuplicateItem>,
        bucket: SmartReviewBucket,
        defaultAction: SmartWordAction? = null
    ): List<SmartDuplicateItem> {
        return items.map { item ->
            if (item.bucket != bucket) item
            else {
                val chosen = defaultAction ?: when (bucket) {
                    SmartReviewBucket.NEW_WORD,
                    SmartReviewBucket.GROUP_A_UNASSIGNED,
                    SmartReviewBucket.POSSIBLE_MATCH -> SmartWordAction.ADD_TO_NEW_THEMA
                    SmartReviewBucket.GROUP_B_ASSIGNED -> {
                        if (item.action == SmartWordAction.MOVE_TO_NEW_THEMA ||
                            item.action == SmartWordAction.KEEP_IN_BOTH_THEMEN
                        ) item.action else SmartWordAction.KEEP_IN_BOTH_THEMEN
                    }
                }
                item.copy(isSelected = true, action = chosen)
            }
        }
    }

    fun deselectAllInBucket(
        items: List<SmartDuplicateItem>,
        bucket: SmartReviewBucket
    ): List<SmartDuplicateItem> {
        return items.map { item ->
            if (item.bucket != bucket) item
            else item.copy(isSelected = false, action = SmartWordAction.KEEP_UNCHANGED)
        }
    }

    fun buildSummary(
        items: List<SmartDuplicateItem>,
        targetThemaName: String,
        targetExistingThemaId: String? = null
    ): SmartActionSummary {
        val newCount = items.count { it.bucket == SmartReviewBucket.NEW_WORD }
        val groupACount = items.count { it.bucket == SmartReviewBucket.GROUP_A_UNASSIGNED }
        val groupBCount = items.count { it.bucket == SmartReviewBucket.GROUP_B_ASSIGNED }
        val possibleCount = items.count { it.bucket == SmartReviewBucket.POSSIBLE_MATCH }

        val addCount = items.count { it.action == SmartWordAction.ADD_TO_NEW_THEMA }
        val createNewCount = items.count { it.action == SmartWordAction.CREATE_AS_NEW_WORD }
        val moveCount = items.count { it.action == SmartWordAction.MOVE_TO_NEW_THEMA }
        val bothCount = items.count { it.action == SmartWordAction.KEEP_IN_BOTH_THEMEN }
        val deleteCount = items.count { it.action == SmartWordAction.DELETE_EXISTING }

        val keepExistingCount = items.count {
            it.bucket != SmartReviewBucket.NEW_WORD && it.action == SmartWordAction.KEEP_UNCHANGED
        }
        val noActionNewCount = items.count {
            it.bucket == SmartReviewBucket.NEW_WORD && it.action == SmartWordAction.KEEP_UNCHANGED
        }

        // Validate action integrity / conflicts before execution
        val invalidForNew = items.firstOrNull {
            it.bucket == SmartReviewBucket.NEW_WORD &&
                (it.action == SmartWordAction.MOVE_TO_NEW_THEMA ||
                    it.action == SmartWordAction.KEEP_IN_BOTH_THEMEN ||
                    it.action == SmartWordAction.DELETE_EXISTING)
        }
        val invalidGroupA = items.firstOrNull {
            it.bucket == SmartReviewBucket.GROUP_A_UNASSIGNED &&
                (it.action == SmartWordAction.MOVE_TO_NEW_THEMA ||
                    it.action == SmartWordAction.KEEP_IN_BOTH_THEMEN ||
                    it.action == SmartWordAction.CREATE_AS_NEW_WORD)
        }
        val invalidGroupB = items.firstOrNull {
            it.bucket == SmartReviewBucket.GROUP_B_ASSIGNED &&
                it.action == SmartWordAction.CREATE_AS_NEW_WORD
        }
        val alreadyInSameTarget = if (!targetExistingThemaId.isNullOrBlank()) {
            items.firstOrNull { item ->
                (item.action == SmartWordAction.MOVE_TO_NEW_THEMA ||
                    item.action == SmartWordAction.KEEP_IN_BOTH_THEMEN ||
                    item.action == SmartWordAction.ADD_TO_NEW_THEMA) &&
                    item.currentThemas.any { it.themaId == targetExistingThemaId }
            }
        } else null

        val requiresThema = (addCount + createNewCount + moveCount + bothCount) > 0
        val conflictError = when {
            invalidForNew != null ->
                "Invalid action '${invalidForNew.action}' for new word '${invalidForNew.parsedEntity.word}'."
            invalidGroupA != null ->
                "Invalid action '${invalidGroupA.action}' for unassigned word '${invalidGroupA.parsedEntity.word}'."
            invalidGroupB != null ->
                "Invalid action '${invalidGroupB.action}' for existing Thema word '${invalidGroupB.parsedEntity.word}'."
            alreadyInSameTarget != null ->
                "'${alreadyInSameTarget.parsedEntity.word}' already belongs to the selected target Thema; choose Keep unchanged instead."
            requiresThema && targetThemaName.trim().isEmpty() ->
                "Please enter a Thema name before applying assignments."
            (addCount + createNewCount + moveCount + bothCount + deleteCount) == 0 ->
                "No changes selected. Choose at least one word to add, move, keep in both, or delete."
            else -> null
        }

        return SmartActionSummary(
            totalImportedRecords = items.size,
            newRecordsCount = newCount,
            groupAUnassignedCount = groupACount,
            groupBAssignedCount = groupBCount,
            possibleMatchCount = possibleCount,
            addToNewThemaCount = addCount,
            createAsNewCount = createNewCount,
            moveToNewThemaCount = moveCount,
            keepInBothCount = bothCount,
            keepExistingCount = keepExistingCount,
            deleteCount = deleteCount,
            noActionCount = noActionNewCount,
            conflictError = conflictError
        )
    }
}
